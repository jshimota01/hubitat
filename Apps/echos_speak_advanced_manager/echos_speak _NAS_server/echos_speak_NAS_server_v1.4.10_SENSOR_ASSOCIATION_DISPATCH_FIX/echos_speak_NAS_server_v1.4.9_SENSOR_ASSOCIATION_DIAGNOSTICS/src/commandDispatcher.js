const alexaWrapper = require('./alexaWrapper');
const logger = require('./logger');

class CommandDispatcher {

  constructor() {
    // Coalesce concurrent reads for the same device so duplicate Hubitat
    // requests do not create duplicate Amazon/alexa-remote2 work.
    this.inFlightFeatureRequests = new Map();
    this.inFlightPlaybackRequests = new Map();

    // Live feature refreshes are acknowledged immediately to Hubitat. The
    // Amazon read continues in the background and its completed result is
    // retained for a one-shot result retrieval.
    this.inFlightFeatureStateRequests = new Map();
    this.latestFeatureStateResults = new Map();

    // Isolated diagnostic: query the same cached Echo sensor entity using
    // entityType ENTITY. This never changes the production APPLIANCE path.
    this.inFlightEntityDiagnosticRequests = new Map();
    this.latestEntityDiagnosticResults = new Map();
    this.featureStateMetrics = { lastStartedAt: null, lastCompletedAt: null, lastElapsedMs: null, lastSerialNumber: null, lastStatus: 'NEVER', lastError: null, completedCount: 0, failedCount: 0 };

    // Amazon Smart Home entity associations are discovery metadata, not
    // something to rediscover during every individual Echo state refresh.
    this.sensorEntityCache = new Map();
    this.sensorEntityCacheUpdatedAt = null;
    this.sensorEntityCacheRefreshInFlight = false;
    this.sensorEntityCacheRefreshCallbacks = [];
    this.sensorEntityCacheInventoryFingerprint = null;

    // A1: Coalesce rapid volume changes per physical Echo.
    // Each Echo has an independent pending target and 1200ms quiet period.
    this.volumeBurstStates = new Map();
    this.volumeTargets = new Map();

    // Latest logical volume transaction for each physical Echo.
    // This is the authoritative volume command state exposed
    // through getDevices().
    this.volumeCommandStates = new Map();
  }

  _beginInFlight(map, key, callback) {
    const existing = map.get(key);

    if (existing) {
      existing.push(callback);
      return false;
    }

    map.set(key, [callback]);
    return true;
  }

  _finishInFlight(map, key, err, result) {
    const callbacks = map.get(key) || [];
    map.delete(key);

    callbacks.forEach(cb => {
      try {
        cb(err, result);
      } catch (callbackErr) {
        logger.error(
          `[CommandDispatcher] Consumer callback threw for in-flight operation [${key}]`,
          {
            error: callbackErr.message || String(callbackErr)
          }
        );
      }
    });
  }

  _getInitialVolume(targetDevice, serialNumber) {
    if (this.volumeTargets.has(serialNumber)) {
      return this.volumeTargets.get(serialNumber);
    }

    const deviceVolume =
      targetDevice &&
      targetDevice.volume !== undefined &&
      targetDevice.volume !== null
        ? parseInt(targetDevice.volume, 10)
        : 30;

    const initial = Number.isNaN(deviceVolume)
      ? 30
      : deviceVolume;

    this.volumeTargets.set(serialNumber, initial);

    return initial;
  }

  _beginVolumeTransaction(serialNumber, target) {
    const commandId =
      `vol-${Date.now()}-${Math.random().toString(36).slice(2, 8)}`;

    const state = {
      volumeCommandState: 'pending',
      volumeCommandTarget: target,
      volumeCommandId: commandId,
      volumeCommandUpdatedAt: Date.now(),
      volumeCommandError: null
    };

    this.volumeCommandStates.set(serialNumber, state);

    logger.info(
      `[CommandDispatcher] VOLUME TRANSACTION PENDING for serial [${serialNumber}]`,
      {
        commandId,
        target
      }
    );

    return commandId;
  }

  _completeVolumeTransaction(serialNumber, commandId, err) {
    const state = this.volumeCommandStates.get(serialNumber);

    // A newer volume transaction has already replaced this one.
    // Never allow a late Amazon callback from the older transaction
    // to modify the newer transaction's state.
    if (!state || state.volumeCommandId !== commandId) {
      logger.warn(
        `[CommandDispatcher] Ignoring stale volume transaction callback for serial [${serialNumber}]`,
        {
          commandId,
          currentCommandId: state
            ? state.volumeCommandId
            : null
        }
      );
      return;
    }

    state.volumeCommandState = err ? 'failed' : 'success';
    state.volumeCommandUpdatedAt = Date.now();
    state.volumeCommandError = err
      ? (err.message || String(err))
      : null;

    logger.info(
      `[CommandDispatcher] VOLUME TRANSACTION ${state.volumeCommandState.toUpperCase()} for serial [${serialNumber}]`,
      {
        commandId,
        target: state.volumeCommandTarget,
        error: state.volumeCommandError
      }
    );
  }

  _queueVolumeBurst(serialNumber, target, sendFinal, callback) {
    const QUIET_PERIOD_MS = 1200;

    let state = this.volumeBurstStates.get(serialNumber);

    if (!state) {
      state = {
        pendingTarget: null,
        timer: null,
        sending: false,
        activeCallbacks: [],
        pendingCallbacks: [],
        activeTransactionId: null,
        pendingTransactionId: null
      };

      this.volumeBurstStates.set(serialNumber, state);
    }

    // Every new request replaces the target for the current
    // pending burst. The newest target always wins.
    state.pendingTarget = target;
    state.pendingCallbacks.push(callback);

    if (state.sending) {
      // Amazon is currently executing another physical command.
      // This starts the next logical transaction.
      if (!state.pendingTransactionId) {
        state.pendingTransactionId =
          this._beginVolumeTransaction(serialNumber, target);
      } else {
        const pendingState =
          this.volumeCommandStates.get(serialNumber);

        if (
          pendingState &&
          pendingState.volumeCommandId === state.pendingTransactionId
        ) {
          pendingState.volumeCommandTarget = target;
          pendingState.volumeCommandUpdatedAt = Date.now();
          pendingState.volumeCommandError = null;
        }
      }
    } else {
      // No physical command is running. This request belongs to
      // the current burst.
      if (!state.activeTransactionId) {
        state.activeTransactionId =
          this._beginVolumeTransaction(serialNumber, target);
      } else {
        const activeState =
          this.volumeCommandStates.get(serialNumber);

        if (
          activeState &&
          activeState.volumeCommandId === state.activeTransactionId
        ) {
          activeState.volumeCommandTarget = target;
          activeState.volumeCommandUpdatedAt = Date.now();
          activeState.volumeCommandError = null;
        }
      }
    }

    // Any new request restarts the 800ms quiet period.
    if (state.timer) {
      clearTimeout(state.timer);
      state.timer = null;
    }

    const flush = () => {
      state.timer = null;

      // A physical Amazon command is already in flight.
      // Do not interfere with it. Any requests received while
      // it is running remain pending and become a separate burst.
      if (state.sending) {
        return;
      }

      const finalTarget = state.pendingTarget;
      const transactionId = state.activeTransactionId;

      if (finalTarget === null || finalTarget === undefined) {
        if (
          !state.sending &&
          !state.timer &&
          state.activeCallbacks.length === 0 &&
          state.pendingCallbacks.length === 0
        ) {
          this.volumeBurstStates.delete(serialNumber);
        }
        return;
      }

      // Move this burst's callbacks to the active command.
      // Requests arriving after this point belong to the next burst.
      const callbacks = state.pendingCallbacks;
      state.activeCallbacks = callbacks;
      state.pendingCallbacks = [];
      state.pendingTarget = null;
      state.sending = true;

      const transactionState =
        this.volumeCommandStates.get(serialNumber);

      if (
        transactionState &&
        transactionState.volumeCommandId === transactionId
      ) {
        transactionState.volumeCommandTarget = finalTarget;
        transactionState.volumeCommandUpdatedAt = Date.now();
      }

      logger.info(
        `[CommandDispatcher] VOLUME BURST FLUSH for serial [${serialNumber}]`,
        {
          finalTarget,
          callbackCount: callbacks.length
        }
      );

      sendFinal(
        finalTarget,
        (err, result) => {
          state.sending = false;
          state.activeCallbacks = [];

          this._completeVolumeTransaction(
            serialNumber,
            transactionId,
            err
          );

          // Complete only the callbacks belonging to the physical
          // command that just finished.
          callbacks.forEach(cb => {
            try {
              cb(err, result);
            } catch (callbackErr) {
              logger.error(
                `[CommandDispatcher] Volume burst callback threw for serial [${serialNumber}]`,
                {
                  error: callbackErr.message || String(callbackErr)
                }
              );
            }
          });

          // If new volume input arrived while the Amazon command
          // was running, it is a NEW burst. Wait for 800ms of
          // silence before sending its newest target.
          if (
            state.pendingTarget !== null &&
            state.pendingTarget !== undefined
          ) {
            state.activeTransactionId =
              state.pendingTransactionId;
            state.pendingTransactionId = null;

            if (!state.timer) {
              state.timer = setTimeout(flush, QUIET_PERIOD_MS);
            }
            return;
          }

          // Nothing else is pending. This burst is completely done.
          if (
            !state.sending &&
            !state.timer &&
            state.pendingCallbacks.length === 0
          ) {
            this.volumeBurstStates.delete(serialNumber);
          }
        }
      );
    };

    state.timer = setTimeout(flush, QUIET_PERIOD_MS);
  }

  getDevices(callback) {
    const alexa = alexaWrapper.alexa;

    if (!alexa || !alexa.serialNumbers) {
      return callback(
        new Error('Alexa instance not initialized or no devices loaded.')
      );
    }

    try {
      const deviceMap = Object.values(alexa.serialNumbers)
        .filter((dev) => dev.deviceFamily !== 'VOX')
        .map((dev) => ({
          ...dev,
          accountName:
            dev.accountName ||
            dev.displayName ||
            'Echo Device',
          deviceFamily:
            dev.deviceFamily ||
            'UNKNOWN',
          deviceType:
            dev.deviceType ||
            'UNKNOWN',
          online:
            dev.online !== undefined
              ? dev.online
              : true,
          currentVolume:
            dev.volume !== undefined
              ? dev.volume
              : null,

          // Latest logical volume transaction for this Echo.
          ...(this.volumeCommandStates.get(dev.serialNumber) || {}),
        }));

      // Sensor associations are refreshed only when the discovered Echo
      // inventory/capability signature changes (including initial startup).
      // Routine /api/devices polling does not repeat the global Smart Home read.
      const inventoryFingerprint = JSON.stringify(deviceMap
        .map(dev => ({
          serialNumber: dev.serialNumber,
          capabilities: Array.isArray(dev.capabilities) ? [...dev.capabilities].sort() : [],
        }))
        .sort((a, b) => String(a.serialNumber).localeCompare(String(b.serialNumber))));

      if (inventoryFingerprint !== this.sensorEntityCacheInventoryFingerprint) {
        this.refreshSensorEntityCache((cacheErr) => {
          if (!cacheErr) {
            this.sensorEntityCacheInventoryFingerprint = inventoryFingerprint;
          } else {
            logger.warn('[CommandDispatcher] Sensor association discovery failed; retaining last known cache and retrying on next inventory change/read:', {
              error: cacheErr.message || String(cacheErr),
              cachedSerialCount: this.sensorEntityCache.size,
            });
          }
          callback(null, deviceMap);
        });
      } else {
        callback(null, deviceMap);
      }

    } catch (err) {
      logger.error('[CommandDispatcher] Error mapping devices:', {
        error: err.message,
      });

      callback(err);
    }
  }


  getDeviceFeatures(serialNumber, callback) {
    const featureStartedAt = Date.now();
    logger.info('[FEATURE TRACE] getDeviceFeatures START', {
      serialNumber,
    });

    const alexa = alexaWrapper.alexa;

    if (!alexa || !alexa.serialNumbers) {
      logger.error('[FEATURE TRACE] getDeviceFeatures ABORT: Alexa instance not initialized', {
        serialNumber,
        elapsedMs: Date.now() - featureStartedAt,
      });
      return callback(new Error('Alexa instance not initialized.'));
    }

    const targetDevice =
      alexa.serialNumbers[serialNumber] ||
      Object.values(alexa.serialNumbers).find(
        (device) => device.serialNumber === serialNumber
      );

    if (!targetDevice) {
      logger.error('[FEATURE TRACE] getDeviceFeatures ABORT: device not found', {
        serialNumber,
        elapsedMs: Date.now() - featureStartedAt,
      });
      return callback(
        new Error(`Device with serialNumber '${serialNumber}' not found.`)
      );
    }

    logger.info('[FEATURE TRACE] getDeviceFeatures DEVICE FOUND', {
      serialNumber,
      deviceFamily: targetDevice.deviceFamily || null,
      capabilityCount: Array.isArray(targetDevice.capabilities)
        ? targetDevice.capabilities.length
        : 0,
    });

    if (this.inFlightEntityDiagnosticRequests.has(serialNumber)) {
      logger.warn('[FEATURE TRACE] getDeviceFeatures BLOCKED during ENTITY diagnostic', { serialNumber });
      return callback(new Error('An ENTITY sensor diagnostic is running for this Echo. Retry the normal feature refresh after the diagnostic completes.'));
    }

    if (
      !this._beginInFlight(
        this.inFlightFeatureRequests,
        serialNumber,
        callback
      )
    ) {
      logger.info('[FEATURE TRACE] getDeviceFeatures COALESCED', {
        serialNumber,
        elapsedMs: Date.now() - featureStartedAt,
      });
      logger.debug(
        `[CommandDispatcher] Coalescing concurrent getDeviceFeatures request for [${serialNumber}]`
      );
      return;
    }

    const complete = (err, result) => {
      logger.info(
        err
          ? '[FEATURE TRACE] getDeviceFeatures COMPLETE ERROR'
          : (result && result.errors && Object.keys(result.errors).length
              ? '[FEATURE TRACE] getDeviceFeatures COMPLETE PARTIAL'
              : '[FEATURE TRACE] getDeviceFeatures COMPLETE SUCCESS'),
        {
          serialNumber,
          elapsedMs: Date.now() - featureStartedAt,
          error: err ? (err.message || String(err)) : null,
          resultKeys: result && typeof result === 'object'
            ? Object.keys(result)
            : [],
          stateKeys: result && result.state
            ? Object.keys(result.state)
            : [],
          errorKeys: result && result.errors
            ? Object.keys(result.errors)
            : [],
        }
      );
      this._finishInFlight(
        this.inFlightFeatureRequests,
        serialNumber,
        err,
        result
      );
    };

    const caps = Array.isArray(targetDevice.capabilities)
      ? targetDevice.capabilities
      : [];

    // CAPABILITIES = what Alexa says the device supports.
    const capabilities = {
      // Normalized capability names used by the Hubitat Parent.
      // The server is the authoritative Amazon -> capability mapping.
      temperatureMeasurement:
        caps.includes('TEMPERATURE_SENSOR'),

      motionSensor:
        caps.includes('MOTION_DETECTION'),

      displayBrightness:
        caps.includes('DISPLAY_BRIGHTNESS_ADJUST'),

      musicPlayer:
        caps.includes('AUDIO_PLAYER'),

      audioVolume:
        caps.includes('VOLUME_SETTING'),

      speechSynthesis:
        caps.includes('ALEXA_VOICE'),

      audioNotification:
        caps.includes('TIMERS_ALARMS_NOTIFICATIONS_VOLUME') ||
        (String(targetDevice.deviceFamily || '').toUpperCase() === 'WHA' && Array.isArray(targetDevice.clusterMembers) && targetDevice.clusterMembers.length > 0),

      notification:
        caps.includes('TIMERS_ALARMS_NOTIFICATIONS_VOLUME'),

      // Echo-specific feature flags.
      display:
        caps.includes('DISPLAY_POWER_TOGGLE') ||
        caps.includes('DISPLAY_BRIGHTNESS_ADJUST') ||
        caps.includes('DISPLAY_ADAPTIVE_BRIGHTNESS'),

      adaptiveBrightness:
        caps.includes('DISPLAY_ADAPTIVE_BRIGHTNESS'),
    };

    // STATE = current values. Unsupported capabilities remain null.
    const state = {
      temperature: null,
      temperatureScale: null,
      motion: null,
      displayBrightness: null,
      displayPower: null,
      adaptiveBrightness: null,
    };

    // ERRORS = supported capabilities whose current state could not be read.
    const errors = {};

    const getSetting = (
      capability,
      methodName,
      propertyName,
      transform,
      next
    ) => {
      if (!caps.includes(capability)) {
        return next();
      }

      if (typeof alexa[methodName] !== 'function') {
        errors[propertyName] =
          `Installed alexa-remote2 does not expose ${methodName}().`;
        return next();
      }

      const settingStartedAt = Date.now();
      logger.info('[FEATURE TRACE] SETTING QUERY START', {
        serialNumber,
        capability,
        methodName,
        propertyName,
      });

      try {
        alexa[methodName](serialNumber, (err, value) => {
          if (err) {
            errors[propertyName] = err.message || String(err);
            logger.warn('[FEATURE TRACE] SETTING QUERY CALLBACK ERROR', {
              serialNumber,
              capability,
              methodName,
              propertyName,
              elapsedMs: Date.now() - settingStartedAt,
              error: err.message || String(err),
            });
          } else {
            state[propertyName] = transform ? transform(value) : value;
            logger.info('[FEATURE TRACE] SETTING QUERY CALLBACK SUCCESS', {
              serialNumber,
              capability,
              methodName,
              propertyName,
              elapsedMs: Date.now() - settingStartedAt,
              valueType: value === null ? 'null' : typeof value,
              hasValue: value !== undefined && value !== null,
            });
          }
          next();
        });
      } catch (err) {
        errors[propertyName] = err.message || String(err);
        logger.error('[FEATURE TRACE] SETTING QUERY SYNCHRONOUS EXCEPTION', {
          serialNumber,
          capability,
          methodName,
          propertyName,
          elapsedMs: Date.now() - settingStartedAt,
          error: err.message || String(err),
        });
        next();
      }
    };

    const finish = () => {
      complete(null, {
        serialNumber: targetDevice.serialNumber,
        capabilities,
        state,
        errors,
      });
    };

    const readSensors = () => {
      const wantsTemperature = capabilities.temperatureMeasurement === true;
      const wantsMotion = capabilities.motionSensor === true;

      if (!wantsTemperature && !wantsMotion) {
        return finish();
      }

      logger.info('[FEATURE TRACE] SENSOR QUERY START', {
        serialNumber,
        wantsTemperature,
        wantsMotion,
      });
      const sensorStartedAt = Date.now();

      this.getSensorState(
        targetDevice,
        wantsTemperature,
        wantsMotion,
        (err, sensorState) => {
          logger.info(
            err
              ? '[FEATURE TRACE] SENSOR QUERY CALLBACK ERROR'
              : (sensorState && sensorState.errors && Object.keys(sensorState.errors).length
                  ? '[FEATURE TRACE] SENSOR QUERY CALLBACK PARTIAL'
                  : '[FEATURE TRACE] SENSOR QUERY CALLBACK COMPLETE'),
            {
              serialNumber,
              elapsedMs: Date.now() - sensorStartedAt,
              error: err ? (err.message || String(err)) : null,
              returnedKeys: sensorState && typeof sensorState === 'object'
                ? Object.keys(sensorState)
                : [],
            }
          );
          if (err) {
            if (wantsTemperature) {
              errors.temperature = err.message || String(err);
            }
            if (wantsMotion) {
              errors.motion = err.message || String(err);
            }
            return finish();
          }

          if (wantsTemperature) {
            state.temperature = sensorState.temperature;
            state.temperatureScale = sensorState.temperatureScale;
          }

          if (wantsMotion) {
            state.motion = sensorState.motion;
          }

          // Preserve sensor-level partial failures in the outer feature result.
          // Without this propagation, getDeviceFeatures() could report SUCCESS
          // even though Amazon returned no temperature or motion state.
          if (sensorState && sensorState.errors && typeof sensorState.errors === 'object') {
            Object.entries(sensorState.errors).forEach(([key, message]) => {
              errors[key] = message;
            });
          }

          finish();
        }
      );
    };

    getSetting(
      'DISPLAY_BRIGHTNESS_ADJUST',
      'getBrightnessSetting',
      'displayBrightness',
      (value) => (value == null ? null : Number(value)),
      () =>
        getSetting(
          'DISPLAY_POWER_TOGGLE',
          'getDisplayPowerSetting',
          'displayPower',
          (value) => (value == null ? null : !!value),
          () =>
            getSetting(
              'DISPLAY_ADAPTIVE_BRIGHTNESS',
              'getAdaptiveBrightnessSetting',
              'adaptiveBrightness',
              (value) => (value == null ? null : !!value),
              readSensors
            )
        )
    );
  }

  refreshSensorEntityCache(callback = () => {}) {
    const alexa = alexaWrapper.alexa;

    if (!alexa || typeof alexa.getSmarthomeDevices !== 'function') {
      return callback(new Error('Installed alexa-remote2 does not expose getSmarthomeDevices().'));
    }

    // Coalesce overlapping fleet-discovery requests. All callers receive the
    // result of the same Amazon Smart Home inventory read.
    if (this.sensorEntityCacheRefreshInFlight) {
      this.sensorEntityCacheRefreshCallbacks.push(callback);
      return;
    }

    this.sensorEntityCacheRefreshInFlight = true;
    this.sensorEntityCacheRefreshCallbacks = [callback];
    const startedAt = Date.now();

    const finish = (err) => {
      const callbacks = this.sensorEntityCacheRefreshCallbacks.splice(0);
      this.sensorEntityCacheRefreshInFlight = false;
      callbacks.forEach(cb => {
        try { cb(err || null); } catch (callbackErr) {
          logger.error('[CommandDispatcher] Sensor cache callback failed:', {
            error: callbackErr.message || String(callbackErr),
          });
        }
      });
    };

    try {
      logger.info('[SENSOR CACHE] Discovery START');
      alexa.getSmarthomeDevices((err, data) => {
        if (err) {
          logger.warn('[SENSOR CACHE] Discovery FAILED; preserving previous cache', {
            elapsedMs: Date.now() - startedAt,
            error: err.message || String(err),
          });
          return finish(err);
        }
        if (!data || typeof data !== 'object') {
          const invalidDataError = new Error('Amazon Smart Home discovery returned an invalid payload.');
          logger.warn('[SENSOR CACHE] Discovery returned invalid payload; preserving previous cache', {
            elapsedMs: Date.now() - startedAt,
          });
          return finish(invalidDataError);
        }

        const appliances = [];
        const seen = new Set();
        const stack = [data];
        while (stack.length) {
          const value = stack.pop();
          if (!value || typeof value !== 'object' || seen.has(value)) continue;
          seen.add(value);
          if (Array.isArray(value)) {
            for (let i = value.length - 1; i >= 0; i--) stack.push(value[i]);
            continue;
          }
          if (Array.isArray(value.alexaDeviceIdentifierList) ||
              value.applianceId || value.entityId || value.applianceKey) {
            appliances.push(value);
          }
          Object.keys(value).forEach(key => stack.push(value[key]));
        }

        const nextCache = new Map();
        const unique = values => [...new Set(values.filter(Boolean).map(String))];

        appliances.forEach(appliance => {
          const identifiers = Array.isArray(appliance.alexaDeviceIdentifierList)
            ? appliance.alexaDeviceIdentifierList : [];
          const serials = unique(identifiers.map(entry =>
            entry && (entry.dmsDeviceSerialNumber || entry.serialNumber)
          ));
          if (!serials.length) return;

          // Alexa exposes distinct legacy appliance IDs and modern entity IDs.
          // Prefer the modern entityId and pair it with ENTITY. Fall back to
          // applianceId/applianceKey only when the discovery record has no
          // entityId, retaining the matching request type with the cached ID.
          const modernEntityId = appliance.entityId;
          const entityId = [
            modernEntityId,
            appliance.applianceId,
            appliance.applianceKey,
          ].find(value => value !== undefined && value !== null && String(value).trim());
          const entityType = modernEntityId && String(modernEntityId).trim()
            ? 'ENTITY'
            : 'APPLIANCE';

          if (!entityId) return;

          const caps = Array.isArray(appliance.capabilities) ? appliance.capabilities : [];
          const supports = name => caps.some(cap => cap &&
            (cap.interfaceName === name || cap.namespace === name));
          const isTemperature = supports('Alexa.TemperatureSensor');
          const isMotion = supports('Alexa.MotionSensor');
          if (!isTemperature && !isMotion) return;

          serials.forEach(serial => {
            const entry = nextCache.get(serial) || {
              entityId: String(entityId),
              entityType,
              temperature: false,
              motion: false,
              entities: [],
            };

            // Retain every Amazon entity record associated with this Echo.
            // The legacy production query still uses the canonical fields
            // above, while diagnostics can now reveal whether capabilities
            // belong to separate entity IDs.
            const candidate = {
              entityId: String(entityId),
              entityType,
              temperature: isTemperature,
              motion: isMotion,
            };
            if (!entry.entities.some(item =>
              item.entityId === candidate.entityId && item.entityType === candidate.entityType
            )) {
              entry.entities.push(candidate);
            }
            // If records for the same serial disagree, prefer a modern ENTITY
            // identifier over a legacy APPLIANCE identifier.
            if (entityType === 'ENTITY' && entry.entityType !== 'ENTITY') {
              entry.entityId = String(entityId);
              entry.entityType = 'ENTITY';
            }

            // Keep exactly one ID per physical Echo. If Amazon returns
            // multiple capability records for the same Echo, retain the
            // first canonical ID and combine only the capability flags.
            entry.temperature = entry.temperature || isTemperature;
            entry.motion = entry.motion || isMotion;
            nextCache.set(serial, entry);
          });
        });

        // Replace only after a successful complete inventory response. An
        // empty/partial error response must never erase a known-good mapping.
        this.sensorEntityCache = nextCache;
        this.sensorEntityCacheUpdatedAt = Date.now();
        logger.info('[SENSOR CACHE] Discovery COMPLETE', {
          elapsedMs: Date.now() - startedAt,
          applianceCount: appliances.length,
          mappedEchoCount: nextCache.size,
          temperatureEntityCount: [...nextCache.values()].filter(v => v.temperature).length,
          motionEntityCount: [...nextCache.values()].filter(v => v.motion).length,
        });
        finish(null);
      });
    } catch (err) {
      logger.error('[SENSOR CACHE] Discovery EXCEPTION; preserving previous cache', {
        elapsedMs: Date.now() - startedAt,
        error: err.message || String(err),
      });
      finish(err);
    }
  }

  getSensorState(targetDevice, wantsTemperature, wantsMotion, callback) {
    const sensorStartedAt = Date.now();
    const alexa = alexaWrapper.alexa;
    const serialNumber = targetDevice && targetDevice.serialNumber;

    logger.info('[SENSOR TRACE] getSensorState START', {
      serialNumber: serialNumber || null,
      wantsTemperature,
      wantsMotion,
      cacheUpdatedAt: this.sensorEntityCacheUpdatedAt,
    });

    if (!alexa || typeof alexa.querySmarthomeDevices !== 'function') {
      return callback(new Error('Installed alexa-remote2 does not expose querySmarthomeDevices().'));
    }
    if (!serialNumber) {
      return callback(new Error('Cannot query Echo sensors without a serialNumber.'));
    }

    const mapping = this.sensorEntityCache.get(serialNumber);
    if (!mapping) {
      const error = new Error(`No cached Amazon Smart Home sensor association exists for serialNumber '${serialNumber}'. Run device discovery to refresh sensor associations.`);
      error.code = 'SENSOR_MAPPING_NOT_CACHED';
      logger.warn('[SENSOR TRACE] No cached sensor mapping; refusing global lookup during individual refresh', {
        serialNumber,
        cacheUpdatedAt: this.sensorEntityCacheUpdatedAt,
      });
      return callback(error);
    }

    const result = { temperature: null, temperatureScale: null, motion: null, errors: {} };

    if (wantsTemperature && !mapping.temperature) {
      result.errors.temperature = `No cached Alexa Smart Home temperature entity was found for serialNumber '${serialNumber}'.`;
    }
    if (wantsMotion && !mapping.motion) {
      result.errors.motion = `No cached Alexa Smart Home motion entity was found for serialNumber '${serialNumber}'.`;
    }
    if (!mapping.entityId) return callback(null, result);

    // Query exactly one cached ID using the entity type paired with it.
    const entityType = mapping.entityType || 'APPLIANCE';
    const requests = [{ entityId: mapping.entityId, entityType }];
    logger.info('[SENSOR TRACE] querySmarthomeDevices START (TARGETED CACHE)', {
      serialNumber,
      entityCount: requests.length,
      entityId: mapping.entityId,
      entityType,
      temperatureAvailable: !!mapping.temperature,
      motionAvailable: !!mapping.motion,
    });

    try {
      alexa.querySmarthomeDevices(requests, entityType, 15000, (stateErr, stateData) => {
        if (stateErr) {
          logger.warn('[SENSOR TRACE] querySmarthomeDevices CALLBACK ERROR', {
            serialNumber,
            elapsedMs: Date.now() - sensorStartedAt,
            error: stateErr.message || String(stateErr),
          });
          return callback(stateErr);
        }

        const states = [];
        const shape = [];
        const stack = [{ value: stateData, path: '$', depth: 0 }];
        const seen = new Set();
        while (stack.length) {
          const item = stack.pop();
          const value = item.value;
          if (!value || typeof value !== 'object' || seen.has(value)) continue;
          seen.add(value);
          if (Array.isArray(value)) {
            if (shape.length < 80) shape.push({ path: item.path, type: 'array', length: value.length });
            for (let i = value.length - 1; i >= 0; i--) {
              stack.push({ value: value[i], path: `${item.path}[${i}]`, depth: item.depth + 1 });
            }
            continue;
          }
          const keys = Object.keys(value);
          if (shape.length < 80) shape.push({ path: item.path, type: 'object', keys: keys.slice(0, 30) });
          // Collect both the documented capabilityStates form and direct state
          // objects. alexa-remote2/Amazon responses have varied across releases.
          if (Array.isArray(value.capabilityStates)) {
            value.capabilityStates.forEach(sensorState => {
              if (typeof sensorState === 'string') {
                try { states.push(JSON.parse(sensorState)); } catch (_) { /* ignore malformed state */ }
              } else if (sensorState && typeof sensorState === 'object') {
                states.push(sensorState);
              }
            });
          }
          if ((value.namespace || value.interfaceName) &&
              (value.name || value.propertyName || value.instance) &&
              (Object.prototype.hasOwnProperty.call(value, 'value') ||
               Object.prototype.hasOwnProperty.call(value, 'state'))) {
            states.push(value);
          }
          if (item.depth < 8) {
            keys.forEach(key => {
              if (key !== 'capabilityStates') {
                stack.push({ value: value[key], path: `${item.path}.${key}`, depth: item.depth + 1 });
              }
            });
          }
        }

        // Safe, target-scoped diagnostics: response structure plus sensor state
        // fields only. Never serialize the complete Amazon response/session.
        logger.info('[SENSOR TRACE] Amazon sensor response shape', {
          serialNumber,
          responseType: Array.isArray(stateData) ? 'array' : typeof stateData,
          responseKeys: stateData && typeof stateData === 'object' && !Array.isArray(stateData)
            ? Object.keys(stateData).slice(0, 40) : null,
          nodeShape: shape,
          extractedStateCount: states.length,
          responseMessage: typeof stateData?.message === 'string' ? stateData.message.slice(0, 240) : null,
          extractedSensorStates: states.slice(0, 40).map(state => ({
            namespace: state.namespace || state.interfaceName || null,
            name: state.name || state.propertyName || null,
            value: state.value !== undefined ? state.value : (state.state !== undefined ? state.state : null),
            timeOfSample: state.timeOfSample || null,
          })),
        });

        states.forEach(sensorState => {
          if (!sensorState || typeof sensorState !== 'object') return;
          const namespace = sensorState.namespace || sensorState.interfaceName;
          const stateName = sensorState.name || sensorState.propertyName;
          const stateValue = sensorState.value !== undefined ? sensorState.value : sensorState.state;
          if (wantsTemperature && namespace === 'Alexa.TemperatureSensor' && stateName === 'temperature') {
            const value = stateValue;
            if (value && typeof value === 'object') {
              if (value.value !== undefined) result.temperature = value.value;
              else if (value.temperature !== undefined) result.temperature = value.temperature;
              result.temperatureScale = value.scale || value.unitOfMeasurement || value.unit || null;
            } else if (value !== undefined && value !== null) {
              result.temperature = value;
            }
          }
          if (wantsMotion && namespace === 'Alexa.MotionSensor' && stateName === 'detectionState') {
            result.motion = stateValue !== undefined ? stateValue : null;
          }
        });

        if (wantsTemperature && result.temperature === null && !result.errors.temperature) {
          result.errors.temperature = `Alexa returned no temperature state for serialNumber '${serialNumber}'.`;
        }
        if (wantsMotion && result.motion === null && !result.errors.motion) {
          result.errors.motion = `Alexa returned no motion state for serialNumber '${serialNumber}'.`;
        }

        logger.info(
          Object.keys(result.errors).length
            ? '[SENSOR TRACE] getSensorState COMPLETE PARTIAL'
            : '[SENSOR TRACE] getSensorState COMPLETE SUCCESS', {
          serialNumber,
          elapsedMs: Date.now() - sensorStartedAt,
          temperaturePresent: result.temperature !== null,
          motionPresent: result.motion !== null,
          errorKeys: Object.keys(result.errors),
        });
        callback(null, result);
      });
    } catch (err) {
      logger.error('[SENSOR TRACE] getSensorState SYNCHRONOUS EXCEPTION', {
        serialNumber,
        elapsedMs: Date.now() - sensorStartedAt,
        error: err.message || String(err),
      });
      callback(err);
    }
  }

  setDeviceFeature(serialNumber, capability, methodName, value, callback) {
    const alexa = alexaWrapper.alexa;

    if (!alexa || !alexa.serialNumbers) {
      return callback(new Error('Alexa instance not initialized.'));
    }

    const targetDevice =
      alexa.serialNumbers[serialNumber] ||
      Object.values(alexa.serialNumbers).find(
        (device) => device.serialNumber === serialNumber
      );

    if (!targetDevice) {
      return callback(
        new Error(`Device with serialNumber '${serialNumber}' not found.`)
      );
    }

    const caps = Array.isArray(targetDevice.capabilities)
      ? targetDevice.capabilities
      : [];

    if (!caps.includes(capability)) {
      return callback(
        new Error(
          `Device '${targetDevice.accountName || serialNumber}' does not advertise capability '${capability}'.`
        )
      );
    }

    if (typeof alexa[methodName] !== 'function') {
      return callback(
        new Error(`Installed alexa-remote2 library does not expose ${methodName}().`)
      );
    }

    try {
      alexa[methodName](serialNumber, value, callback);
    } catch (err) {
      callback(err);
    }
  }


  getPlaybackState(serialNumber, callback) {
    const alexa = alexaWrapper.alexa;

    if (!alexa || !alexa.serialNumbers) {
      return callback(new Error('Alexa instance not initialized.'));
    }

    const targetDevice =
      alexa.serialNumbers[serialNumber] ||
      Object.values(alexa.serialNumbers).find(
        (device) => device.serialNumber === serialNumber
      );

    if (!targetDevice) {
      return callback(
        new Error(`Device with serialNumber '${serialNumber}' not found.`)
      );
    }

    if (typeof alexa.getPlayerInfo !== 'function') {
      return callback(
        new Error(
          'Installed alexa-remote2 library does not expose getPlayerInfo().'
        )
      );
    }

    if (
      !this._beginInFlight(
        this.inFlightPlaybackRequests,
        serialNumber,
        callback
      )
    ) {
      logger.debug(
        `[CommandDispatcher] Coalescing concurrent getPlaybackState request for [${serialNumber}]`
      );
      return;
    }

    const complete = (err, result) => {
      this._finishInFlight(
        this.inFlightPlaybackRequests,
        serialNumber,
        err,
        result
      );
    };

    const startedAt = Date.now();

    logger.info(
      `[CommandDispatcher] START 'getPlaybackState' for serial [${serialNumber}]`
    );

    try {
      alexa.getPlayerInfo(serialNumber, (err, response) => {
        const durationMs = Date.now() - startedAt;

        if (err) {
          logger.error(
            `[CommandDispatcher] CALLBACK ERROR 'getPlaybackState' for serial [${serialNumber}] after ${durationMs}ms`,
            {
              errorCode: err.code || null,
              errorMessage: err.message || String(err)
            }
          );

          return complete(err);
        }

        const playerInfo = response?.playerInfo || {};

        // Normalize track artwork metadata for Hubitat clients.
        // Prefer mainArt (typically 600px) and fall back to miniArt.
        const trackArt =
          playerInfo.mainArt?.url ||
          playerInfo.miniArt?.url ||
          playerInfo.template?.art?.url ||
          null;

        const trackArtContentType =
          playerInfo.mainArt?.contentType ||
          playerInfo.miniArt?.contentType ||
          null;

        const mediaProvider =
          playerInfo.provider?.providerName ||
          null;

        const state =
          typeof playerInfo.state === 'string'
            ? playerInfo.state.toUpperCase()
            : null;

        const result = {
          serialNumber: targetDevice.serialNumber,
          deviceType: targetDevice.deviceType || null,
          state,
          playing: state === 'PLAYING',

          title: playerInfo.infoText?.title || null,

          artist: playerInfo.infoText?.subText1 || null,

          album: playerInfo.infoText?.subText2 || null,

          trackImage: trackArt,

          trackImageContentType: trackArtContentType,

          trackImageHtml: trackArt
            ? `<img src="${trackArt}" alt="Album Art" />`
            : null,

          mediaProvider,

          progressSeconds:
            playerInfo.progress?.mediaProgress != null
              ? Number(playerInfo.progress.mediaProgress) / 1000
              : null,

          mediaLengthSeconds:
            playerInfo.progress?.mediaLength != null
              ? Number(playerInfo.progress.mediaLength) / 1000
              : null,

          muted:
            playerInfo.volume?.muted !== undefined
              ? !!playerInfo.volume.muted
              : null,

          volume:
            playerInfo.volume?.volume !== undefined
              ? playerInfo.volume.volume
              : null,

          playerInfo,
        };

        logger.info(
          `[CommandDispatcher] CALLBACK SUCCESS 'getPlaybackState' for serial [${serialNumber}] after ${durationMs}ms`,
          {
            state: result.state,
            playing: result.playing
          }
        );

        complete(null, result);
      });

    } catch (err) {
      logger.error(
        `[CommandDispatcher] EXCEPTION 'getPlaybackState' for serial [${serialNumber}]`,
        {
          error: err.message || String(err)
        }
      );

      complete(err);
    }
  }


  /*
   * Issue play/pause and verify the resulting player state.
   *
   * alexa-remote2 can execute sendCommand() successfully on the Echo
   * without invoking its completion callback.  Therefore play/pause
   * cannot use the normal callback timeout wrapper as proof of success.
   *
   * We issue the command, then poll the authoritative player state.
   */
  playPauseAndVerify(serialNumber, command, callback) {
    const alexa = alexaWrapper.alexa;

    if (!alexa || !alexa.serialNumbers) {
      return callback(new Error('Alexa instance not initialized.'));
    }

    const expectedState =
      command === 'pause'
        ? 'PAUSED'
        : 'PLAYING';

    const startedAt = Date.now();

    logger.info(
      `[CommandDispatcher] START '${command}/verify' for serial [${serialNumber}]`,
      {
        expectedState
      }
    );

    let commandIssued = false;
    let completed = false;
    let pollTimer = null;
    let hardTimeout = null;

    const cleanup = () => {
      if (pollTimer) {
        clearTimeout(pollTimer);
        pollTimer = null;
      }

      if (hardTimeout) {
        clearTimeout(hardTimeout);
        hardTimeout = null;
      }
    };

    const finish = (err, result) => {
      if (completed) {
        return;
      }

      completed = true;
      cleanup();

      const durationMs = Date.now() - startedAt;

      if (err) {
        logger.error(
          `[CommandDispatcher] '${command}/verify' FAILED for serial [${serialNumber}] after ${durationMs}ms`,
          {
            errorCode: err.code || null,
            errorMessage: err.message || String(err)
          }
        );
      } else {
        logger.info(
          `[CommandDispatcher] '${command}/verify' SUCCESS for serial [${serialNumber}] after ${durationMs}ms`,
          {
            state: result?.state || null,
            playing: result?.playing
          }
        );
      }

      callback(err, result);
    };

    const pollState = () => {
      if (completed) {
        return;
      }

      try {
        alexa.getPlayerInfo(serialNumber, (err, response) => {
          if (completed) {
            return;
          }

          if (!err) {
            const playerInfo = response?.playerInfo || {};

            const state =
              typeof playerInfo.state === 'string'
                ? playerInfo.state.toUpperCase()
                : null;

            if (state === expectedState) {
              const targetDevice =
                alexa.serialNumbers[serialNumber] ||
                Object.values(alexa.serialNumbers).find(
                  (device) => device.serialNumber === serialNumber
                );

              const result = {
                serialNumber,
                deviceType: targetDevice?.deviceType || null,
                state,
                playing: state === 'PLAYING',

                title: playerInfo.infoText?.title || null,
                artist: playerInfo.infoText?.subText1 || null,
                album: playerInfo.infoText?.subText2 || null,

                progressSeconds:
                  playerInfo.progress?.mediaProgress != null
                    ? Number(playerInfo.progress.mediaProgress) / 1000
                    : null,

                mediaLengthSeconds:
                  playerInfo.progress?.mediaLength != null
                    ? Number(playerInfo.progress.mediaLength) / 1000
                    : null,

                muted:
                  playerInfo.volume?.muted !== undefined
                    ? !!playerInfo.volume.muted
                    : null,

                volume:
                  playerInfo.volume?.volume !== undefined
                    ? playerInfo.volume.volume
                    : null,

                playerInfo,
              };

              return finish(null, result);
            }
          }

          pollTimer = setTimeout(pollState, 500);
        });

      } catch (err) {
        pollTimer = setTimeout(pollState, 500);
      }
    };

    /*
     * Do not wait for sendCommand()'s callback.
     *
     * The callback has already been demonstrated to be unreliable
     * for pause on this server: the Echo paused but the callback
     * never arrived.
     */
    try {
      alexa.sendCommand(
        serialNumber,
        command,
        null,
        (err, response) => {
          logger.info(
            `[CommandDispatcher] '${command}' Alexa callback received for serial [${serialNumber}]`,
            {
              hasError: !!err,
              errorCode: err?.code || null,
              errorMessage: err?.message || null,
              responseType: response ? typeof response : null,
              response:
                response && typeof response === 'object'
                  ? response
                  : response ?? null
            }
          );
        }
      );

      commandIssued = true;

      logger.info(
        `[CommandDispatcher] '${command}' issued to serial [${serialNumber}]; verifying player state`
      );

      pollState();

    } catch (err) {
      return finish(err);
    }

    /*
     * Five seconds is enough for the Echo state to propagate.
     * This is NOT the old 15-second command callback timeout.
     */
    hardTimeout = setTimeout(() => {
      if (completed) {
        return;
      }

      const err = new Error(
        `Alexa command '${command}' was issued but the player state did not reach '${expectedState}' within 5000ms.`
      );

      err.code = 'PLAYBACK_VERIFY_TIMEOUT';

      finish(err);

    }, 5000);
  }


  startDeviceFeatureState(serialNumber, callback) {
    const alexa = alexaWrapper.alexa;
    if (!alexa || !alexa.serialNumbers) {
      return callback(new Error('Alexa instance not initialized.'));
    }
    const targetDevice = alexa.serialNumbers[serialNumber] ||
      Object.values(alexa.serialNumbers).find(device => device.serialNumber === serialNumber);
    if (!targetDevice) return callback(new Error(`Device with serialNumber '${serialNumber}' not found.`));

    const existing = this.inFlightFeatureStateRequests.get(serialNumber);
    if (existing) {
      return callback(null, { status: 'pending', serialNumber, startedAt: existing.startedAt, message: 'Live feature-state request is already running.' });
    }

    const startedAt = Date.now();
    this.inFlightFeatureStateRequests.set(serialNumber, { startedAt });
    this.featureStateMetrics.lastStartedAt = new Date(startedAt).toISOString();
    this.featureStateMetrics.lastSerialNumber = serialNumber;
    this.featureStateMetrics.lastStatus = 'PENDING';
    this.featureStateMetrics.lastError = null;

    // The existing canonical collector continues to own capability-aware
    // display and sensor reads. Its callback is now detached from the HTTP
    // request, so slow Amazon sensor callbacks cannot hold the socket open.
    this.getDeviceFeatures(serialNumber, (err, result) => {
      const completedAt = Date.now();
      this.inFlightFeatureStateRequests.delete(serialNumber);
      const elapsedMs = completedAt - startedAt;
      if (err) {
        const failed = { status: 'FAILED', serialNumber, completedAt: new Date(completedAt).toISOString(), elapsedMs, state: {}, errors: { request: err.message || String(err) } };
        this.latestFeatureStateResults.set(serialNumber, failed);
        this.featureStateMetrics.lastStatus = 'FAILED';
        this.featureStateMetrics.lastError = err.message || String(err);
        this.featureStateMetrics.failedCount++;
      } else {
        const state = result && result.state && typeof result.state === 'object' ? result.state : {};
        const errors = result && result.errors && typeof result.errors === 'object' ? result.errors : {};
        const hasLiveValue = Object.keys(state).some(key => state[key] !== null && state[key] !== undefined);
        const status = Object.keys(errors).length ? (hasLiveValue ? 'PARTIAL' : 'FAILED') : 'COMPLETE';
        const completed = { status, serialNumber, completedAt: new Date(completedAt).toISOString(), elapsedMs, capabilities: result && result.capabilities ? result.capabilities : {}, state, errors };
        this.latestFeatureStateResults.set(serialNumber, completed);
        this.featureStateMetrics.lastStatus = status;
        this.featureStateMetrics.lastError = Object.keys(errors).length ? Object.values(errors).join('; ') : null;
        if (status === 'COMPLETE') this.featureStateMetrics.completedCount++;
        else this.featureStateMetrics.failedCount++;
      }
      this.featureStateMetrics.lastCompletedAt = new Date(completedAt).toISOString();
      this.featureStateMetrics.lastElapsedMs = elapsedMs;
      logger.info('[FEATURE STATE] Background request completed', {
        serialNumber, status: this.featureStateMetrics.lastStatus, elapsedMs,
        stateKeys: this.latestFeatureStateResults.get(serialNumber)?.state ? Object.keys(this.latestFeatureStateResults.get(serialNumber).state) : [],
        errorKeys: this.latestFeatureStateResults.get(serialNumber)?.errors ? Object.keys(this.latestFeatureStateResults.get(serialNumber).errors) : []
      });
    });

    callback(null, { status: 'pending', serialNumber, startedAt: new Date(startedAt).toISOString(), message: 'Live feature-state request accepted; Amazon query continues in background.' });
  }

  startEntitySensorDiagnostic(serialNumber, callback, sensorType = 'all', entityIdOverride = null, entityTypeOverride = null) {
    const normalizedSensor = String(sensorType || 'all').toLowerCase();
    if (!['all', 'temperature', 'motion'].includes(normalizedSensor)) {
      return callback(new Error("sensorType must be 'temperature', 'motion', or 'all'."));
    }

    // Diagnostic requests must specify the ID and its matching Amazon type.
    // Never infer either value from the production cache: that could recreate
    // the UUID/APPLIANCE mismatch this diagnostic is intended to eliminate.
    const entityId = typeof entityIdOverride === 'string' ? entityIdOverride.trim() : '';
    const entityType = typeof entityTypeOverride === 'string' ? entityTypeOverride.trim().toUpperCase() : '';
    if (!entityId) return callback(new Error("payload.entityId is required for sensor diagnostics."));
    if (!['ENTITY', 'APPLIANCE'].includes(entityType)) {
      return callback(new Error("payload.entityType is required and must be 'ENTITY' or 'APPLIANCE'."));
    }

    const uuidPattern = /^[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}$/i;
    if (entityType === 'ENTITY' && !uuidPattern.test(entityId)) {
      return callback(new Error("ENTITY requires a UUID entityId; use entityType 'APPLIANCE' for a legacy applianceId."));
    }
    if (entityType === 'APPLIANCE' && uuidPattern.test(entityId)) {
      return callback(new Error("APPLIANCE cannot be paired with a UUID entityId; use entityType 'ENTITY'."));
    }

    const resultKey = `${serialNumber}:${entityType}:${normalizedSensor}`;
    const alexa = alexaWrapper.alexa;
    if (!alexa || typeof alexa.querySmarthomeDevices !== 'function' || !alexa.serialNumbers) {
      return callback(new Error('Alexa instance or querySmarthomeDevices() is unavailable.'));
    }
    const targetDevice = alexa.serialNumbers[serialNumber] ||
      Object.values(alexa.serialNumbers).find(device => device.serialNumber === serialNumber);
    if (!targetDevice) return callback(new Error(`Device with serialNumber '${serialNumber}' not found.`));

    if (this.inFlightEntityDiagnosticRequests.has(serialNumber)) {
      const pending = this.inFlightEntityDiagnosticRequests.get(serialNumber);
      return callback(null, { status: 'pending', serialNumber, entityType: pending.entityType, entityId: pending.entityId, sensorType: pending.sensorType, startedAt: new Date(pending.startedAt).toISOString(), message: 'A sensor diagnostic is already running for this Echo. Retrieve it before starting another.' });
    }
    if (this.inFlightFeatureStateRequests.has(serialNumber) || this.inFlightFeatureRequests.has(serialNumber)) {
      return callback(new Error('A normal feature-state request is already running for this Echo. Wait for it to finish before starting the diagnostic.'));
    }

    const startedAt = Date.now();
    const requests = [{ entityId, entityType }];
    const requestBody = { stateRequests: requests };
    this.inFlightEntityDiagnosticRequests.set(serialNumber, { startedAt, entityId, entityType, sensorType: normalizedSensor, resultKey });
    logger.info('[SENSOR DIAGNOSTIC] EXACT AMAZON REQUEST', {
      serialNumber,
      method: 'POST',
      path: '/api/phoenix/state',
      requestBody: JSON.stringify(requestBody),
      entityCount: requests.length
    });

    try {
      // alexa-remote2 passes object entries through unchanged. The explicit
      // entityType in each stateRequests entry is therefore authoritative.
      alexa.querySmarthomeDevices(requests, entityType, 15000, (err, data) => {
        const completedAt = Date.now();
        this.inFlightEntityDiagnosticRequests.delete(serialNumber);
        const elapsedMs = completedAt - startedAt;
        if (err) {
          const failed = { status: 'FAILED', serialNumber, entityType, sensorType: normalizedSensor, entityId, completedAt: new Date(completedAt).toISOString(), elapsedMs, error: err.message || String(err) };
          this.latestEntityDiagnosticResults.set(resultKey, failed);
          logger.warn('[SENSOR DIAGNOSTIC] CALLBACK ERROR', failed);
          return;
        }

        const states = [];
        const stack = [data];
        const seen = new Set();
        while (stack.length) {
          const value = stack.pop();
          if (!value || typeof value !== 'object' || seen.has(value)) continue;
          seen.add(value);
          if (Array.isArray(value)) {
            value.forEach(item => stack.push(item));
            continue;
          }
          if (Array.isArray(value.capabilityStates)) {
            value.capabilityStates.forEach(item => {
              if (typeof item === 'string') {
                try { states.push(JSON.parse(item)); } catch (_) { /* malformed state omitted */ }
              } else if (item && typeof item === 'object') states.push(item);
            });
          }
          if ((value.namespace || value.interfaceName) &&
              (value.name || value.propertyName || value.instance) &&
              (Object.prototype.hasOwnProperty.call(value, 'value') || Object.prototype.hasOwnProperty.call(value, 'state'))) {
            states.push(value);
          }
          Object.keys(value).forEach(key => { if (key !== 'capabilityStates') stack.push(value[key]); });
        }

        const allNormalizedStates = states.map(item => ({
          namespace: item.namespace || item.interfaceName || null,
          name: item.name || item.propertyName || item.instance || null,
          value: item.value !== undefined ? item.value : (item.state !== undefined ? item.state : null),
          timeOfSample: item.timeOfSample || null
        }));
        const wantedNamespace = normalizedSensor === 'temperature' ? 'Alexa.TemperatureSensor'
          : normalizedSensor === 'motion' ? 'Alexa.MotionSensor' : null;
        const normalizedStates = wantedNamespace
          ? allNormalizedStates.filter(item => item.namespace === wantedNamespace)
          : allNormalizedStates;
        const responseErrors = Array.isArray(data && data.errors)
          ? data.errors.map(item => ({ code: item && item.code || null, message: item && item.message || null }))
          : [];
        const isRateLimited = typeof (data && data.message) === 'string' && /too many requests|try again in some time/i.test(data.message);
        const result = {
          status: isRateLimited ? 'RATE_LIMITED' : (normalizedStates.length ? 'COMPLETE' : 'PARTIAL'),
          serialNumber,
          entityType,
          sensorType: normalizedSensor,
          allExtractedStateCount: allNormalizedStates.length,
          entityId,
          requestBody,
          completedAt: new Date(completedAt).toISOString(),
          elapsedMs,
          responseType: Array.isArray(data) ? 'array' : typeof data,
          responseKeys: data && typeof data === 'object' && !Array.isArray(data) ? Object.keys(data) : [],
          responseMessage: data && typeof data.message === 'string' ? data.message.slice(0, 300) : null,
          responseErrors,
          deviceStateCount: Array.isArray(data && data.deviceStates) ? data.deviceStates.length : null,
          extractedStateCount: normalizedStates.length,
          states: normalizedStates
        };
        this.latestEntityDiagnosticResults.set(resultKey, result);
        logger.info('[SENSOR DIAGNOSTIC] COMPLETE', {
          serialNumber, entityType, entityId, requestBody,
          elapsedMs, sensorType: normalizedSensor, status: result.status,
          responseKeys: result.responseKeys, deviceStateCount: result.deviceStateCount,
          extractedStateCount: result.extractedStateCount,
          namespaces: [...new Set(normalizedStates.map(item => item.namespace).filter(Boolean))],
          responseMessage: result.responseMessage, responseErrors
        });
      });
    } catch (err) {
      this.inFlightEntityDiagnosticRequests.delete(serialNumber);
      logger.error('[SENSOR DIAGNOSTIC] SYNCHRONOUS ERROR', { serialNumber, entityType, entityId, error: err.message || String(err) });
      return callback(err);
    }

    callback(null, { status: 'pending', serialNumber, entityType, sensorType: normalizedSensor, entityId, requestBody, startedAt: new Date(startedAt).toISOString(), message: `Single ${entityType} sensor diagnostic accepted. The exact stateRequests body is included for verification.` });
  }

  getEntitySensorDiagnosticResult(serialNumber, callback, sensorType = 'all', entityType = 'ENTITY') {
    const normalizedSensor = String(sensorType || 'all').toLowerCase();
    const normalizedType = String(entityType || 'ENTITY').toUpperCase();
    if (!['all', 'temperature', 'motion'].includes(normalizedSensor)) {
      return callback(new Error("sensorType must be 'all', 'temperature', or 'motion'."));
    }
    if (!['ENTITY', 'APPLIANCE'].includes(normalizedType)) {
      return callback(new Error("entityType must be 'ENTITY' or 'APPLIANCE'."));
    }
    const pending = this.inFlightEntityDiagnosticRequests.get(serialNumber);
    if (pending && pending.entityType === normalizedType && pending.sensorType === normalizedSensor) {
      return callback(null, { status: 'pending', serialNumber, entityType: normalizedType, sensorType: normalizedSensor, entityId: pending.entityId, startedAt: new Date(pending.startedAt).toISOString() });
    }
    if (pending) {
      return callback(null, { status: 'pending_other_test', serialNumber, entityType: pending.entityType, sensorType: pending.sensorType, message: 'A different sensor diagnostic is currently running for this Echo.' });
    }
    const result = this.latestEntityDiagnosticResults.get(`${serialNumber}:${normalizedType}:${normalizedSensor}`);
    if (!result) return callback(null, { status: 'unavailable', serialNumber, entityType: normalizedType, sensorType: normalizedSensor, message: 'No completed diagnostic is available for this entity type and sensor test.' });
    return callback(null, result);
  }

  getDeviceFeatureStateResult(serialNumber, callback) {
    const pending = this.inFlightFeatureStateRequests.get(serialNumber);
    if (pending) {
      return callback(null, { status: 'pending', serialNumber, startedAt: new Date(pending.startedAt).toISOString() });
    }
    const result = this.latestFeatureStateResults.get(serialNumber);
    if (!result) return callback(null, { status: 'unavailable', serialNumber, message: 'No completed live feature-state result is available.' });
    callback(null, result);
  }

  getSensorAssociationDiagnostics(serialNumber, callback) {
    if (!serialNumber) {
      return callback(new Error("Missing 'serialNumber' for getSensorAssociationDiagnostics command."));
    }
    const mapping = this.sensorEntityCache.get(serialNumber);
    if (!mapping) {
      return callback(null, {
        status: 'NOT_CACHED',
        serialNumber,
        cacheUpdatedAt: this.sensorEntityCacheUpdatedAt
          ? new Date(this.sensorEntityCacheUpdatedAt).toISOString() : null,
        message: 'No sensor association is currently cached for this Echo. Request GET /api/devices to trigger inventory discovery.'
      });
    }
    const entities = Array.isArray(mapping.entities) ? mapping.entities : [];
    return callback(null, {
      status: 'COMPLETE',
      serialNumber,
      cacheUpdatedAt: this.sensorEntityCacheUpdatedAt
        ? new Date(this.sensorEntityCacheUpdatedAt).toISOString() : null,
      canonicalMapping: {
        entityId: mapping.entityId,
        entityType: mapping.entityType,
        temperature: !!mapping.temperature,
        motion: !!mapping.motion
      },
      candidateEntityCount: entities.length,
      candidateEntities: entities,
      capabilityEntityCounts: {
        temperature: entities.filter(item => item.temperature).length,
        motion: entities.filter(item => item.motion).length
      }
    });
  }

  getMonitoringDiagnostics() {
    const cacheValues = [...this.sensorEntityCache.values()];
    return {
      sensorAssociationCache: {
        mappedEchoCount: this.sensorEntityCache.size,
        temperatureEntityCount: cacheValues.filter(value => value.temperature).length,
        motionEntityCount: cacheValues.filter(value => value.motion).length,
        lastDiscoveryAt: this.sensorEntityCacheUpdatedAt ? new Date(this.sensorEntityCacheUpdatedAt).toISOString() : null,
        discoveryInFlight: this.sensorEntityCacheRefreshInFlight
      },
      liveFeatureState: {
        pendingCount: this.inFlightFeatureStateRequests.size,
        lastStartedAt: this.featureStateMetrics.lastStartedAt,
        lastCompletedAt: this.featureStateMetrics.lastCompletedAt,
        lastElapsedMs: this.featureStateMetrics.lastElapsedMs,
        lastSerialNumber: this.featureStateMetrics.lastSerialNumber,
        lastStatus: this.featureStateMetrics.lastStatus,
        lastError: this.featureStateMetrics.lastError,
        completedCount: this.featureStateMetrics.completedCount,
        failedCount: this.featureStateMetrics.failedCount
      }
    };
  }

  // Public diagnostics command/API alias. Keep the monitoring snapshot in
  // one implementation so the HTTP route and command interface stay aligned.
  diagnostics() {
    return this.getMonitoringDiagnostics();
  }

  dispatch(serialNumber, command, payload = {}, callback) {
    // Diagnostics are local in-memory snapshots; they do not require an
    // initialized Alexa client or a target Echo serial number.
    if (command === 'getMonitoringDiagnostics' || command === 'diagnostics') {
      return callback(null, this[command]());
    }

    const alexa = alexaWrapper.alexa;

    if (!alexa || !alexa.serialNumbers) {
      return callback(new Error('Alexa instance not initialized.'));
    }

    if (command === 'getDeviceFeatures') {
      if (!serialNumber) {
        return callback(
          new Error(
            "Missing 'serialNumber' for getDeviceFeatures command."
          )
        );
      }

      return this.getDeviceFeatures(serialNumber, callback);
    }

    if (command === 'getDeviceFeatureState' || command === 'getDeviceFeaturesAsync') {
      if (!serialNumber) return callback(new Error(`Missing 'serialNumber' for ${command} command.`));
      return this.startDeviceFeatureState(serialNumber, callback);
    }

    if (command === 'diagnoseSensorEntity' || command === 'getEntitySensorDiagnostic') {
      if (!serialNumber) return callback(new Error(`Missing 'serialNumber' for ${command} command.`));
      return this.startEntitySensorDiagnostic(serialNumber, callback, 'all', payload.entityId, payload.entityType);
    }

    if (command === 'diagnoseSensorEntityResult' || command === 'getEntitySensorDiagnosticResult') {
      if (!serialNumber) return callback(new Error(`Missing 'serialNumber' for ${command} command.`));
      return this.getEntitySensorDiagnosticResult(serialNumber, callback, 'all', payload.entityType || 'ENTITY');
    }

    if (command === 'diagnoseSensorEntityTemperature' || command === 'diagnoseSensorEntityMotion') {
      if (!serialNumber) return callback(new Error(`Missing 'serialNumber' for ${command} command.`));
      const sensorType = command.endsWith('Temperature') ? 'temperature' : 'motion';
      return this.startEntitySensorDiagnostic(serialNumber, callback, sensorType, payload.entityId, payload.entityType);
    }

    if (command === 'diagnoseSensorEntityTemperatureResult' || command === 'diagnoseSensorEntityMotionResult') {
      if (!serialNumber) return callback(new Error(`Missing 'serialNumber' for ${command} command.`));
      const sensorType = command.endsWith('TemperatureResult') ? 'temperature' : 'motion';
      return this.getEntitySensorDiagnosticResult(serialNumber, callback, sensorType, payload.entityType || 'ENTITY');
    }

    if (command === 'getSensorAssociationDiagnostics') {
      if (!serialNumber) return callback(new Error("Missing 'serialNumber' for getSensorAssociationDiagnostics command."));
      return this.getSensorAssociationDiagnostics(serialNumber, callback);
    }

    if (command === 'getDeviceFeaturesResult' || command === 'getDeviceFeatureStateResult') {
      if (!serialNumber) return callback(new Error("Missing 'serialNumber' for getDeviceFeatureStateResult command."));
      return this.getDeviceFeatureStateResult(serialNumber, callback);
    }

    if (command === 'getPlaybackState') {
      if (!serialNumber) {
        return callback(
          new Error(
            "Missing 'serialNumber' for getPlaybackState command."
          )
        );
      }

      return this.getPlaybackState(serialNumber, callback);
    }

    const isMultiTarget =
      Array.isArray(serialNumber) && serialNumber.length > 1;

    const targetDevice =
      !isMultiTarget
        ? (
            alexa.serialNumbers[serialNumber] ||
            Object.values(alexa.serialNumbers).find(
              (device) => device.serialNumber === serialNumber
            )
          )
        : null;

    // Multi-device serial arrays are currently supported only by commands
    // that alexa-remote2 can target as a single sequence. The raw command
    // passes the array through unchanged to sendSequenceCommand().
    if (!targetDevice && command !== 'announceAll' && !(isMultiTarget && command === 'raw')) {
      return callback(
        new Error(
          `Device with serialNumber '${serialNumber}' not found.`
        )
      );
    }

    const invokeAlexa = (operation, send, completion = callback, logPayload = payload) => {
      const startedAt = Date.now();
      let finished = false;

      logger.info(
        `[CommandDispatcher] START '${operation}' for serial [${serialNumber}]`,
        {
          payload: logPayload
        }
      );

      const finish = (err, result) => {
        const durationMs = Date.now() - startedAt;

        if (finished) {
          logger.warn(
            `[CommandDispatcher] LATE CALLBACK '${operation}' for serial [${serialNumber}] after timeout`,
            {
              durationMs,
              error: err ? (err.message || String(err)) : null
            }
          );

          return;
        }

        finished = true;
        clearTimeout(timeoutHandle);

        if (err) {
          logger.error(
            `[CommandDispatcher] CALLBACK ERROR '${operation}' for serial [${serialNumber}] after ${durationMs}ms`,
            {
              errorType: typeof err,
              errorName: err.name || null,
              errorCode: err.code || null,
              errorMessage: err.message || String(err)
            }
          );

        } else {
          logger.info(
            `[CommandDispatcher] CALLBACK SUCCESS '${operation}' for serial [${serialNumber}] after ${durationMs}ms`,
            {
              resultType:
                result === null
                  ? 'null'
                  : typeof result,

              hasResult:
                result !== undefined &&
                result !== null
            }
          );
        }

        completion(err, result);
      };

      const timeoutHandle = setTimeout(() => {
        const durationMs = Date.now() - startedAt;

        const err = new Error(
          `Alexa command '${operation}' did not complete within 7500ms.`
        );

        err.code = 'COMMAND_TIMEOUT';

        if (finished) {
          return;
        }

        finished = true;

        logger.error(
          `[CommandDispatcher] TIMEOUT '${operation}' for serial [${serialNumber}] after ${durationMs}ms`,
          {
            errorCode: err.code
          }
        );

        completion(err);

      }, 7500);

      try {
        send(finish);

      } catch (err) {
        finish(err);
      }
    };


    switch (command) {

      case 'speak':

        if (!payload.text) {
          return callback(
            new Error(
              "Missing 'text' in payload for speak command."
            )
          );
        }

        // When a voice is supplied, use Alexa SSML voice selection.
        // Without a voice, preserve the existing normal speak behavior.
        const selectedVoice =
          typeof payload.voice === 'string'
            ? payload.voice.trim()
            : '';

        let sequenceCommand = 'speak';
        let sequencePayload = payload.text;

        if (selectedVoice) {
          const escapeXmlText = (value) =>
            String(value)
              .replace(/&/g, '&amp;')
              .replace(/</g, '&lt;')
              .replace(/>/g, '&gt;');

          const escapeXmlAttribute = (value) =>
            String(value)
              .replace(/&/g, '&amp;')
              .replace(/</g, '&lt;')
              .replace(/>/g, '&gt;')
              .replace(/"/g, '&quot;')
              .replace(/'/g, '&apos;');

          sequenceCommand = 'ssml';

          sequencePayload =
            `<speak><voice name="${escapeXmlAttribute(selectedVoice)}">` +
            `${escapeXmlText(payload.text)}` +
            `</voice></speak>`;
        }

        invokeAlexa(
          selectedVoice ? 'speak/ssml' : 'speak',
          (done) => {
            // WHA virtual endpoints accept the command at the bridge/API
            // level but do not produce speech on the physical members.
            // alexa-remote2 v8.1.1 accepts an array here, but its
            // sendSequenceCommand() implementation resolves only the first
            // array element for the device substitution. Therefore WHA
            // speak/SSML must be dispatched individually to every physical
            // cluster member.
            const isWha =
              targetDevice &&
              String(targetDevice.deviceFamily || '').toUpperCase() === 'WHA' &&
              Array.isArray(targetDevice.clusterMembers) &&
              targetDevice.clusterMembers.length > 0;

            if (!isWha) {
              alexa.sendSequenceCommand(
                serialNumber,
                sequenceCommand,
                sequencePayload,
                done
              );
              return;
            }

            const members = targetDevice.clusterMembers;

            logger.info('[CommandDispatcher] WHA speak expanded to physical cluster members', {
              whaSerialNumber: serialNumber,
              clusterMembers: members,
              sequenceCommand,
              dispatchMode: 'individual'
            });

            let pending = members.length;
            let firstError = null;
            const results = [];

            members.forEach((memberSerial, index) => {
              try {
                alexa.sendSequenceCommand(
                  memberSerial,
                  sequenceCommand,
                  sequencePayload,
                  (err, result) => {
                    if (err && !firstError) {
                      firstError = err;
                    }

                    results[index] = result;
                    pending -= 1;

                    if (pending === 0) {
                      done(firstError, results);
                    }
                  }
                );
              } catch (err) {
                if (!firstError) {
                  firstError = err;
                }

                results[index] = null;
                pending -= 1;

                if (pending === 0) {
                  done(firstError, results);
                }
              }
            });
          }
        );

        break;


      case 'announce':

        if (!payload.text) {
          return callback(
            new Error(
              "Missing 'text' in payload for announcement."
            )
          );
        }

        invokeAlexa('announce', (done) => {
          let announcementTarget = serialNumber;

          if (
            targetDevice &&
            String(targetDevice.deviceFamily || '').toUpperCase() === 'WHA' &&
            Array.isArray(targetDevice.clusterMembers) &&
            targetDevice.clusterMembers.length > 0
          ) {
            announcementTarget = targetDevice.clusterMembers;
            logger.info('[CommandDispatcher] WHA announce expanded to physical cluster members', {
              whaSerialNumber: serialNumber,
              clusterMembers: announcementTarget
            });
          }

          alexa.sendSequenceCommand(
            announcementTarget,
            'announcement',
            payload.text,
            done
          );
        });

        break;


      case 'stop':

        // Proper Alexa device stop. Do not alias Stop to Pause.
        invokeAlexa('stop/deviceStop', (done) => {
          alexa.sendSequenceCommand(
            serialNumber,
            'deviceStop',
            null,
            done
          );
        });

        break;


      case 'announceAll': {

        if (!payload.text) {
          return callback(
            new Error(
              "Missing 'text' in payload for announceAll."
            )
          );
        }

        const allSerials =
          Object.keys(alexa.serialNumbers);

        if (allSerials.length === 0) {
          return callback(
            new Error(
              'No Alexa devices are available.'
            )
          );
        }

        let completed = 0;
        const errors = [];

        allSerials.forEach((sNum) => {

          alexa.sendSequenceCommand(
            sNum,
            'announcement',
            payload.text,
            (err) => {

              if (err) {
                errors.push({
                  serialNumber: sNum,
                  error: err.message,
                });
              }

              completed++;

              if (
                completed ===
                allSerials.length
              ) {

                if (errors.length > 0) {
                  return callback(null, {
                    status: 'partial_success',
                    errors,
                  });
                }

                callback(null, {
                  status: 'success',
                });
              }
            }
          );
        });

        break;
      }


      case 'volume': {

        if (payload.level === undefined) {
          return callback(
            new Error(
              "Missing 'level' (0-100) in payload."
            )
          );
        }

        const vol =
          parseInt(payload.level, 10);

        if (
          Number.isNaN(vol) ||
          vol < 0 ||
          vol > 100
        ) {
          return callback(
            new Error(
              "Invalid 'level'. Volume must be a number from 0 to 100."
            )
          );
        }

        this.volumeTargets.set(serialNumber, vol);

        this._queueVolumeBurst(
          serialNumber,
          vol,
          (finalTarget, done) => {
            invokeAlexa(
              'volume',
              (sendDone) => {
alexa.sendSequenceCommand(
                  serialNumber,
                  'volume',
                  finalTarget,
                  sendDone
                );
              },
              done,
              { level: finalTarget }
            );
          },
          callback
        );

        break;
      }


      case 'volumeUp': {

        const currentVol = this._getInitialVolume(
          targetDevice,
          serialNumber
        );

        const newVol = Math.min(100, currentVol + 5);

        this.volumeTargets.set(serialNumber, newVol);

        this._queueVolumeBurst(
          serialNumber,
          newVol,
          (finalTarget, done) => {
            invokeAlexa(
              'volume',
              (sendDone) => {
alexa.sendSequenceCommand(
                  serialNumber,
                  'volume',
                  finalTarget,
                  sendDone
                );
              },
              done,
              { level: finalTarget }
            );
          },
          callback
        );

        break;
      }


      case 'volumeDown': {

        const currentVol = this._getInitialVolume(
          targetDevice,
          serialNumber
        );

        const newVol = Math.max(0, currentVol - 5);

        this.volumeTargets.set(serialNumber, newVol);

        this._queueVolumeBurst(
          serialNumber,
          newVol,
          (finalTarget, done) => {
            invokeAlexa(
              'volume',
              (sendDone) => {
alexa.sendSequenceCommand(
                  serialNumber,
                  'volume',
                  finalTarget,
                  sendDone
                );
              },
              done,
              { level: finalTarget }
            );
          },
          callback
        );

        break;
      }


      case 'play':
      case 'pause':

        /*
         * Do NOT use invokeAlexa() here.
         *
         * alexa-remote2 may execute the command on the Echo
         * without invoking its completion callback.
         *
         * Instead, issue the command and verify the resulting
         * player state through getPlayerInfo().
         */
        return this.playPauseAndVerify(
          serialNumber,
          command,
          callback
        );


      case 'nextTrack':

        invokeAlexa('nextTrack/next', (done) => {

          alexa.sendCommand(
            serialNumber,
            'next',
            done
          );

        });

        break;


      case 'previousTrack':

        invokeAlexa(
          'previousTrack/previous',
          (done) => {

            alexa.sendCommand(
              serialNumber,
              'previous',
              done
            );

          }
        );

        break;


      case 'getDisplayBrightness':
        if (!targetDevice.capabilities?.includes('DISPLAY_BRIGHTNESS_ADJUST')) {
          return callback(new Error(`Device '${targetDevice.accountName || serialNumber}' does not advertise DISPLAY_BRIGHTNESS_ADJUST.`));
        }
        invokeAlexa('getDisplayBrightness', (done) => {
          alexa.getBrightnessSetting(serialNumber, done);
        });
        break;


      case 'setDisplayBrightness': {
        if (payload.level === undefined) {
          return callback(new Error("Missing 'level' (0-100) in payload for setDisplayBrightness."));
        }

        const brightness = Number(payload.level);
        if (!Number.isFinite(brightness) || brightness < 0 || brightness > 100) {
          return callback(new Error("Invalid 'level'. Display brightness must be a number from 0 to 100."));
        }

        invokeAlexa('setDisplayBrightness', (done) => {
          this.setDeviceFeature(
            serialNumber,
            'DISPLAY_BRIGHTNESS_ADJUST',
            'setBrightnessSetting',
            brightness,
            done
          );
        });
        break;
      }


      case 'getDisplayPower':
        if (!targetDevice.capabilities?.includes('DISPLAY_POWER_TOGGLE')) {
          return callback(new Error(`Device '${targetDevice.accountName || serialNumber}' does not advertise DISPLAY_POWER_TOGGLE.`));
        }
        invokeAlexa('getDisplayPower', (done) => {
          alexa.getDisplayPowerSetting(serialNumber, done);
        });
        break;


      case 'setDisplayPowerOn':
        invokeAlexa('setDisplayPowerOn', (done) => {
          this.setDeviceFeature(
            serialNumber,
            'DISPLAY_POWER_TOGGLE',
            'setDisplayPowerSetting',
            true,
            done
          );
        });
        break;


      case 'setDisplayPowerOff':
        invokeAlexa('setDisplayPowerOff', (done) => {
          this.setDeviceFeature(
            serialNumber,
            'DISPLAY_POWER_TOGGLE',
            'setDisplayPowerSetting',
            false,
            done
          );
        });
        break;


      case 'getAdaptiveBrightness':
        if (!targetDevice.capabilities?.includes('DISPLAY_ADAPTIVE_BRIGHTNESS')) {
          return callback(new Error(`Device '${targetDevice.accountName || serialNumber}' does not advertise DISPLAY_ADAPTIVE_BRIGHTNESS.`));
        }
        invokeAlexa('getAdaptiveBrightness', (done) => {
          alexa.getAdaptiveBrightnessSetting(serialNumber, done);
        });
        break;


      case 'setAdaptiveBrightnessOn':
        invokeAlexa('setAdaptiveBrightnessOn', (done) => {
          this.setDeviceFeature(
            serialNumber,
            'DISPLAY_ADAPTIVE_BRIGHTNESS',
            'setAdaptiveBrightnessSetting',
            true,
            done
          );
        });
        break;


      case 'setAdaptiveBrightnessOff':
        invokeAlexa('setAdaptiveBrightnessOff', (done) => {
          this.setDeviceFeature(
            serialNumber,
            'DISPLAY_ADAPTIVE_BRIGHTNESS',
            'setAdaptiveBrightnessSetting',
            false,
            done
          );
        });
        break;


      case 'dnd': {

        const dndState =
          payload.state === true ||
          payload.state === 'true';

        invokeAlexa('dnd', (done) => {

          alexa.setDoNotDisturb(
            serialNumber,
            dndState,
            done
          );

        });

        break;
      }


      case 'voiceCmdAsText':

        if (!payload.text) {
          return callback(
            new Error(
              "Missing 'text' in payload for voiceCmdAsText command."
            )
          );
        }

        // Public Echos Speak API command is voiceCmdAsText.
        // alexa-remote2 internally calls this sequence operation textCommand.
        invokeAlexa(
          'voiceCmdAsText/textCommand',
          (done) => {

            alexa.sendSequenceCommand(
              serialNumber,
              'textCommand',
              payload.text,
              done
            );

          }
        );

        break;


      case 'raw':

        // serialNumber may be either one physical Echo serial or an array
        // of physical Echo serials. Keep an array intact so alexa-remote2
        // can construct a multi-device sequence target.
        if (!payload.rawCommand) {
          return callback(
            new Error(
              "Missing 'rawCommand' in payload for raw execution."
            )
          );
        }

        invokeAlexa(
          `raw/${payload.rawCommand}`,
          (done) => {

            alexa.sendSequenceCommand(
              serialNumber,
              payload.rawCommand,
              payload.rawPayload || null,
              done
            );

          }
        );

        break;


      default:

        callback(
          new Error(
            `Command '${command}' is not supported by the bridge dispatcher.`
          )
        );

        break;
    }
  }
}

module.exports = new CommandDispatcher();