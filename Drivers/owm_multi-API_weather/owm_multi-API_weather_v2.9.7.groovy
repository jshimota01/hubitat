/**
 * OpenWeatherMap Multi-API Weather Driver
 * Platform: Hubitat Elevation
 * Compatible with One Call API 2.5, 3.0, and 4.0 Keys
 * Capabilities: Temperature, Illuminance, Barometric Pressure, Relative Humidity, Ultraviolet Index
 
	Licensed under the Apache License, Version 2.0 (the 'License'); you may not use this file except
	in compliance with the License. You may obtain a copy of the License at:

	http://www.apache.org/licenses/LICENSE-2.0

	Unless required by applicable law or agreed to in writing, software distributed under the License
	is distributed on an 'AS IS' BASIS, WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express
	or implied. See the License for the specific language governing permissions and limitations under
	the License.
	
**/
/**
	This is a complete rewrite of the original driver done by James Shimota.  This driver is designed to fit 
	a number of needs and does both Tile generation for dashboards AND attributes useful for functions within Hubitat Elevation Rules
	and other apps by the community.  It was original written with the intent of staying a private code work, but I felt
	that there may be value to others in the community.
	The original was title Weather-Alerts and was very Alert tile centric I felt.  It also relied on multiple sources such 
	as OpenWeatherMaps (OWM) and National Weather Service (NWS).  The data returned on NWS was frequently bad and not accurate for 
	my location - I'm in the farm country of Oregon and that created a problem since the City would often say 'local area' instead
	of my actual city!
	
	Icons and Images - there are multiple sources of images used in this driver.  The original base path is the OWM API,
	but the base path can also use the Alternate Path which defaults to the Hubitat Public space.  In addition, there are 
	images from the an app written previously for the Moon Phase, and that also includes a dynamic 'shading' svg if desired.
	Wind Direction images are available from my repo - and if there are no wind direction images, icons are used.
	
	VERSIONS:
	v2.9.7  12/23/26	jshimota	Polling Log Clarity: Moved detailed poll/deferred diagnostics from INFO to DEBUG; retained the scheduled-poll start message and added a concise scheduled-poll completion message with duration and outcome.
	v2.9.6  12/02/26	jshimota	Diagnostics: Replaced unsupported high-resolution timing calls with Hubitat-supported now() timing; split weather and dashboard tile events; added tile generation counts/durations and unchanged tile suppression counts. Preserved existing polling, location lookup, weather calculations, tiles, and preference behavior.
	v2.9.5  11/15/26	jshimota	Preference-Change Sequencing Fix: Retained raw OWM API measurements in state so unit preference updates immediately recalculate converted values, capability unit metadata, formatted text, Beaufort descriptions, and tiles from authoritative raw inputs without ever pairing stale numbers with new units; safely clears affected attributes if raw data is absent and clears capability unit metadata when 'none' is selected.
	v2.9.4  11/15/26	jshimota	Unit Consistency & Metadata Fix: Reordered current pressure dispatch before humidity for accurate g/kg³ mixing ratios; fixed Beaufort wind fallback unit conversion to m/s; standardized human-readable unit labels (km/h, m/s) and 'none' suffix suppression across text attributes and tiles; removed hardcoded degree/percent symbols in tiles; synchronized unit attributes and capability event unit metadata on install, update, and poll.
	v2.9.3  11/03/26	jshimota	Typography Fix: Added font-family:sans-serif to currentMoonPhaseTile CSS overlay class (.x) to prevent Android 12 WebView serif font fallback.
	v2.9.2  10/28/26	jshimota	MoonPhase Migration Fix: Migrated the tested OWM TEST v1.0.30 SVG generation logic into production, restoring compact path syntax, lunar image markup, and solid #000c shading; retained the TEST near-new-moon special case and lunar_surface.png path handling.
	v2.9.1  10/28/26	jshimota	Tile Reliability Fixes: Forecast precipitation now falls back to stored converted attributes when API maps omit rain/snow; debug badge length is measured from the badge-free HTML and alert description budgeting uses the actual badge length rather than a hard-coded estimate.
	v2.9.0  10/28/26	jshimota	Tile Migration Release: Transferred the validated Alerts, Currently, Forecast, and MoonPhase tile HTML/CSS from OWM TEST v1.0.30 while preserving production weather processing and the v2.8.10 Moon Phase SVG rendering fix.
	v2.1.0	07/15/26	jshimota	start point

	[KEEP-EXACT] See possible changelog.txt for past changelog history versions v2.1.1 - v2.8.9

**/

import groovy.transform.Field

@Field Map owmRuntimeMetrics = [:]

static String version()    {  return '2.9.7'  }

metadata {
    definition(
            name: "OpenWeatherMap Multi-API Weather Driver",
            namespace: "jshimota",
            author: "James Shimota",
            importUrl: "https://raw.githubusercontent.com/jshimota01/hubitat/main/Drivers/owm_multi-API_weather/owm_multi-API_weather.groovy"
    ) {
        capability "Sensor"
        capability "Refresh"
        capability "Initialize"
        
        // - Core Capabilities
        capability "TemperatureMeasurement"
        capability "IlluminanceMeasurement"
        capability "PressureMeasurement"
        capability "RelativeHumidityMeasurement"
        capability "UltravioletIndex"

        // - Custom Driver Attributes
        attribute "betwixt", "string"
        attribute "overrideCity", "string"
        attribute "overrideLongitude", "number"
        attribute "overrideLatitude", "number"
        attribute "pressureUnit", "string"
        attribute "temperatureUnit", "string"
        attribute "windSpeedUnit", "string"
        attribute "illuminanceUnit", "string"
        attribute "humidityUnit", "string"
        
        // - Api specific response attributes
        attribute "apiTimezone", "string"
        attribute "apiTimezoneOffset", "number"
        attribute "apiLatitude", "number"
        attribute "apiLongitude", "number"
        
        // - Alert attributes
        attribute "currentAlert", "string"
        attribute "currentAlertDesc", "string"
        attribute "currentAlertSender", "string"
        attribute "currentAlertDescFull", "string"
        
        // - Calculated Solar Angle attributes
        attribute "currentSunAltitude", "number"
        attribute "currentSunAzimuth", "number"
        attribute "currentSunAltitudeText", "string"
        attribute "currentSunAzimuthText", "string"
        
        // - Calculated Moon Angle attributes
        attribute "currentMoonAltitude", "number"
        attribute "currentMoonAzimuth", "number"
        attribute "currentMoonAltitudeText", "string"
        attribute "currentMoonAzimuthText", "string"

        // - Current unique attributes
        attribute "currentSnowfall", "number"
        attribute "currentRainfall", "number"
        attribute "currentFeelsLike", "number"
        attribute "currentTemperature", "number"

        // - Next Hour Short-Term Precipitation attributes (Rain, Sleet, Snow)
        attribute "precipNextHrCurrentRate", "number"
        attribute "precipNextHrCurrentRateText", "string"
        attribute "precipNextHrPeakRate", "number"
        attribute "precipNextHrPeakRateText", "string"
        attribute "precipNextHrAccumulation", "number"
        attribute "precipNextHrAccumulationText", "string"
        attribute "precipNextHrStartMinutes", "number"
        attribute "precipNextHrStopMinutes", "number"
        attribute "precipNextHrSummaryText", "string"

        // - Current unique derived attributes
        attribute "currentHumidityText", "string"
        attribute "currentIlluminanceText", "string"
        attribute "currentPressureText", "string"
        attribute "currentTemperatureText", "string"
        attribute "currentWindSpeedDescText", "string"
        attribute "currentSnowfallText", "string"
        attribute "currentRainfallText", "string"
        attribute "currentVisibility", "number"
        attribute "currentTwilightBeginTime", "number"
        attribute "currentSolarNoonTime", "number"
        attribute "currentTwilightEndTime", "number"
        attribute "currentIsDay", "enum", ["true","false"]
        attribute "currentWindDirCardinal", "string"
        attribute "currentWindDirFull", "string"
        attribute "currentWindDirImageUrl", "string"
        attribute "currentWindDirectionImage", "string"
        attribute "currentTwilightBeginTimeText", "string"
        attribute "currentSolarNoonTimeText", "string"
        attribute "currentTwilightEndTimeText", "string"
        attribute "currentVisibilityText", "string"
        attribute "currentWeatherSummaryText", "string"
        attribute "currentWindSummaryText", "string"

        // - Current Condition attributes
        attribute "currentConditionCode", "number"
        attribute "currentConditionType", "string"
        attribute "currentConditionTypeDesc", "string"
        attribute "currentConditionImageName", "string"
        
        // - Current Condition derived attribute
        attribute "currentConditionAltImage", "string"
        attribute "currentConditionIconImg", "string"
        attribute "currentConditionTypeAltDesc", "string"

        // - Current attributes (commonly found in both current and forecast)
        attribute "currentSunriseTime", "number"
        attribute "currentSunsetTime", "number"
        attribute "currentIlluminance", "number"
        attribute "currentPressure", "number"
        attribute "currentHumidity", "number"
        attribute "currentDewPoint", "number"
        attribute "currentUVI", "number"
        attribute "currentCloudPCT", "number"
        attribute "currentWindGust", "number"
        attribute "currentWindDeg", "number"
        attribute "currentWindSpeed", "number"
        attribute "currentWindSpeedText", "string"
        attribute "currentSunriseTimeText", "string"
        attribute "currentSunsetTimeText", "string"
        
        // - Forecast today unique attributes
        attribute "todaySunriseTime", "number"
        attribute "todaySunsetTime", "number"
        attribute "todayMoonriseTime", "number"
        attribute "todayMoonsetTime", "number"
        attribute "todayMoonPhase", "number"
        attribute "todaySummary", "string"
        attribute "todayTempMin", "number"
        attribute "todayTempNight", "number"
        attribute "todayTempMax", "number"
        attribute "todayTempEve", "number"
        attribute "todayTempMorn", "number"
        attribute "todayTempDay", "number"
        attribute "todayFeelsLikeDay", "number"
        attribute "todayFeelsLikeNight", "number"
        attribute "todayFeelsLikeEve", "number"
        attribute "todayFeelsLikeMorn", "number"
        attribute "todayPressure", "number"
        attribute "todayHumidity", "number"
        attribute "todayDewPoint", "number"
        attribute "todayWindGust", "number"
        attribute "todayWindDeg", "number"
        attribute "todayWindSpeed", "number"
        attribute "todayWindSpeedText", "string"
        attribute "todayWindSpeedDescText", "string"
        attribute "todayCloudPCT", "number"
        attribute "todayPOP", "number"
        attribute "todayRain", "number"
        attribute "todaySnow", "number"
        attribute "todayUVI", "number"
        attribute "todaySunriseTimeText", "string"
        attribute "todaySunsetTimeText", "string"
        attribute "todayMoonriseTimeText", "string"
        attribute "todayMoonsetTimeText", "string"
                
        // - Forecast tomorrow unique attributes
        attribute "tomSunriseTime", "number"
        attribute "tomSunsetTime", "number"
        attribute "tomMoonriseTime", "number"
        attribute "tomMoonsetTime", "number"
        attribute "tomMoonPhase", "number"
        attribute "tomSummary", "string"
        attribute "tomTempMin", "number"
        attribute "tomTempNight", "number"
        attribute "tomTempMax", "number"
        attribute "tomTempEve", "number"
        attribute "tomTempMorn", "number"
        attribute "tomTempDay", "number"
        attribute "tomFeelsLikeDay", "number"
        attribute "tomFeelsLikeNight", "number"
        attribute "tomFeelsLikeEve", "number"
        attribute "tomFeelsLikeMorn", "number"
        attribute "tomPressure", "number"
        attribute "tomHumidity", "number"
        attribute "tomDewPoint", "number"
        attribute "tomWindGust", "number"
        attribute "tomWindDeg", "number"
        attribute "tomWindSpeed", "number"
        attribute "tomWindSpeedText", "string"
        attribute "tomWindSpeedDescText", "string"
        attribute "tomCloudPCT", "number"
        attribute "tomPOP", "number"
        attribute "tomRain", "number"
        attribute "tomSnow", "number"
        attribute "tomUVI", "number"
        attribute "tomSunriseTimeText", "string"
        attribute "tomSunsetTimeText", "string"
        attribute "tomMoonriseTimeText", "string"
        attribute "tomMoonsetTimeText", "string"

        // - Forecast tomorrow dayafter unique attributes
        attribute "tdaSunriseTime", "number"
        attribute "tdaSunsetTime", "number"
        attribute "tdaMoonriseTime", "number"
        attribute "tdaMoonsetTime", "number"
        attribute "tdaMoonPhase", "number"
        attribute "tdaSummary", "string"
        attribute "tdaTempMin", "number"
        attribute "tdaTempNight", "number"
        attribute "tdaTempMax", "number"
        attribute "tdaTempEve", "number"
        attribute "tdaTempMorn", "number"
        attribute "tdaTempDay", "number"
        attribute "tdaFeelsLikeDay", "number"
        attribute "tdaFeelsLikeNight", "number"
        attribute "tdaFeelsLikeEve", "number"
        attribute "tdaFeelsLikeMorn", "number"
        attribute "tdaPressure", "number"
        attribute "tdaHumidity", "number"
        attribute "tdaDewPoint", "number"
        attribute "tdaWindGust", "number"
        attribute "tdaWindDeg", "number"
        attribute "tdaWindSpeed", "number"
        attribute "tdaWindSpeedText", "string"
        attribute "tdaWindSpeedDescText", "string"
        attribute "tdaCloudPCT", "number"
        attribute "tdaPOP", "number"
        attribute "tdaRain", "number"
        attribute "tdaSnow", "number"
        attribute "tdaUVI", "number"
        attribute "tdaSunriseTimeText", "string"
        attribute "tdaSunsetTimeText", "string"
        attribute "tdaMoonriseTimeText", "string"
        attribute "tdaMoonsetTimeText", "string"

        // - Forecast unique derived attributes
        attribute "todayWindDirCardinal", "string"
        attribute "tomWindDirCardinal", "string"
        attribute "tdaWindDirCardinal", "string"
        attribute "todayWindDirFull", "string"
        attribute "tomWindDirFull", "string"
        attribute "tdaWindDirFull", "string"
        attribute "todayWindDirImageUrl", "string"
        attribute "tomWindDirImageUrl", "string"
        attribute "tdaWindDirImageUrl", "string"
        attribute "todayWindDirectionImage", "string"
        attribute "tomWindDirectionImage", "string"
        attribute "tdaWindDirectionImage", "string"
        attribute "todayDate", "number"
        attribute "tomDate", "number"
        attribute "tdaDate", "number"
        attribute "todayDateText", "string"
        attribute "tomDateText", "string"
        attribute "tdaDateText", "string"
        attribute "todayMoonPhaseText", "string"
        attribute "tomMoonPhaseText", "string"
        attribute "tdaMoonPhaseText", "string"
		
		// - Moon Phase attributes
        attribute "todayMoonPhaseSvgImage", "string"
        attribute "tomMoonPhaseSvgImage", "string"
        attribute "tdaMoonPhaseSvgImage", "string"
        attribute "todayMoonPhasePngImageUrl", "string"
        attribute "tomMoonPhasePngImageUrl", "string"
        attribute "tdaMoonPhasePngImageUrl", "string"
        attribute "todayMoonPhaseEmojiIcon", "string"
        attribute "tomMoonPhaseEmojiIcon", "string"
        attribute "tdaMoonPhaseEmojiIcon", "string"
		
		// - Wind Direction Emoji Attributes
        attribute "currentWindDirectionEmojiIcon", "string"
        attribute "todayWindDirectionEmojiIcon", "string"
        attribute "tomWindDirectionEmojiIcon", "string"
        attribute "tdaWindDirectionEmojiIcon", "string"

		// - Forecast Weather Condition Attributes
        attribute "todayConditionCode", "number"
        attribute "todayConditionType", "string"
        attribute "todayConditionTypeDesc", "string"
        attribute "todayConditionTypeAltDesc", "string"
        attribute "todayConditionImageName", "string"
        attribute "todayConditionAltImage", "string"

        attribute "tomConditionCode", "number"
        attribute "tomConditionType", "string"
        attribute "tomConditionTypeDesc", "string"
        attribute "tomConditionTypeAltDesc", "string"
        attribute "tomConditionImageName", "string"
        attribute "tomConditionAltImage", "string"

        attribute "tdaConditionCode", "number"
        attribute "tdaConditionType", "string"
        attribute "tdaConditionTypeDesc", "string"
        attribute "tdaConditionTypeAltDesc", "string"
        attribute "tdaConditionImageName", "string"
        attribute "tdaConditionAltImage", "string"

		// - Tiles
        attribute "currentAlertTile", "string"
        attribute "3DayForecastTile", "string"
        attribute "currentTile", "string"
        attribute "currentMoonPhaseTile", "string"
        
        command "clearAllDriverStates"
        command "clearAllAttributes"
        command "clearAllSchedules"
        command "pollOWM"
    }

    preferences {
        input name: "apiKey", type: "text", title: "API Key", description: "Enter your OpenWeatherMap API Key here<br><b>Required by OpenWeatherMaps</b>", required: true
        input name: "apiSelection", type: "enum", title: "API Version", options: ["2.5": "One Call 2.5 (Obsolete!)","3.0": "One Call 3.0", "4.0": "One Call 4.0"], defaultValue: "3.0", description: "Select your API Key version here<br><b>Required by OpenWeatherMaps</b><br><i>*Note: 2.5 API is now obsolete as of June 2024</i><br><i>*Note: 4.0 API key uses 3.0 API poll method</i>", required: true
        
        // Optional City field that dynamically overrides latitude/longitude if populated
        input name: "overrideCity", type: "text", title: "Base Override - City", description: "Optional - Will attempt to geo lookup and override <b>ALL</b> latitude/longitude values<br><b>Default:(empty)</b><br><i>EG: Portland, OR or London, UK.<br>*Note: Overrides Latitude/Longitude parameters of Hub <b>AND</b> values configured below</i>", required: false
		
		// Optional Image location & API payload overrides
        input name: "altIconLoc", type: "text", title: "Base Override - Icon Location", description: "Optional - Icon Source Location:<br><i>blank for default OWM location<br>https://tinyurl.com/icnqz/ (Which redirects directly to the<br>Hubitat Community Weather Icons repository)</i>", required: false
        input name: "altMoonPhaseImagePath", type: "text", title: "Base Override - Moon Phase Image Location", description: "Optional - Moon Phase Image Source Location:<br><i>blank for default Moon Phase Image location<br>https://raw.githubusercontent.com/thebearmay/hubitat/main/moonPhaseRes/<br>(Supplied by @thebearmay of the Hubitat community who wrote & maintains the original MoonPhase Tile driver)</i>", required: false
        input name: "altWindDirectionImageLoc", type: "text", title: "Base Override - Wind Direction Image Location", description: "Optional - Wind Direction Image Source Location:<br><i>If not used, Wind Direction icons are used</i>", required: false
        input name: "overrideMinutelyExclude", type: "bool", title: "Base Override - Gather Short-Term Precipitation Data", description: "Turn ON to retrieve 60-minute precipitation forecast data during scheduled API calls (Precipitation = Rain, Sleet & Snow) (Does not increase API call quantity)<br><i>*Formatted using the Precision & Unit settings for Precipitation.</i><br>Default: <b>OFF</b> (Excluded)", defaultValue: false, required: true

        input name: "overrideLatitude", type: "decimal", title: "Base Override - Latitude", description: "Optional - Leave blank to use Hub location", required: false
        input name: "overrideLongitude", type: "decimal", title: "Base Override - Longitude", description: "Optional - Leave blank to use Hub location", required: false
        input name: "altIconsEnable", type: "bool", title: "Base Override - Use Alternative Icons?", description: "Turn ON to use alternate icons from configured path, or OFF to use standard OpenWeatherMap icons.<br><b>Note:</b> Alternate icons are only used when this is ON <i>and</i> Base Override - Icon Location is populated; if path is blank, standard OpenWeatherMap icons are used as a fallback.", defaultValue: false, required: true
        
        // Display Precision Selector Options
        input name: "precisionHumid", type: "enum", title: "Display Decimal Precision - Humidity", options: ["0": "0 Places", "1": "1 Place", "2": "2 Places"], description: "Choice of decimal precision for humidity readings in logging and tiles<br>Default: <b>0</b><br><i>EG: 1, 1.5, 1.55</i>", defaultValue: "0", required: true
        input name: "precisionPrecip", type: "enum", title: "Display Decimal Precision - Precipitation (Rain/Sleet/Snow)", options: ["0": "0 Places", "1": "1 Place", "2": "2 Places"], description: "Choice of decimal precision for precipitation in tiles, short-term metrics, and logging<br>Default: <b>2</b><br><i>EG: 1, 1.5, 1.55</i>", defaultValue: "2", required: true
        input name: "precisionPress", type: "enum", title: "Display Decimal Precision - Pressure", options: ["0": "0 Places", "1": "1 Place", "2": "2 Places"], description: "Choice of decimal precision for barometer readings in logging and tiles<br>Default: <b>2</b><br><i>EG: 30mb,30.5mb, 30.55mb</i>", defaultValue: "2", required: true
        input name: "precisionSunMoonAngles", type: "enum", title: "Display Decimal Precision - Sun/Moon Angles", options: ["0": "0 Places", "1": "1 Place", "2": "2 Places"], description: "Choice of decimal precision for sun and moon angle (altitude and azimuth) readings in logging and tiles<br>Default: <b>0</b><br><i>EG(with Unit): 149°, 149.5°, 149.55°</i>", defaultValue: "0", required: true
        input name: "precisionTemp", type: "enum", title: "Display Decimal Precision - Temperature", options: ["0": "0 Places", "1": "1 Place", "2": "2 Places"], description: "Choice of decimal precision for temperature readings in logging and tiles<br>Default: <b>2</b><br><i>EG(with Unit): 70°F, 70.3°F, 70.55°F</i>", defaultValue: "2", required: true
        input name: "precisionWind", type: "enum", title: "Display Decimal Precision - Wind Speed", options: ["0": "0 Places", "1": "1 Place", "2": "2 Places"], description: "Choice of decimal precision for wind speed readings in logging and tiles<br>Default: <b>2</b><br><i>EG (with Unit): 12 mph, 12.7 mph, 12.77 mph</i>", defaultValue: "2", required: true
        
        // Display Date/Time Format Selectors
        input name: "DateTimeForm", type: "enum", title: "Display Format - Date & Time Attributes", options: ["1": "M/d/yyyy h:mm a", "2": "M/d/yyyy HH:mm", "3": "MM/dd/yyyy h:mm a", "4": "MM/dd/yyyy HH:mm", "5": "d/M/yyyy h:mm a", "6": "d/M/yyyy HH:mm", "7": "dd/MM/yyyy h:mm a", "8": "dd/MM/yyyy HH:mm", "9": "yyyy/MM/dd HH:mm", "10": "Unix, UTC (native)"], description: "Choice of date & time format used in tiles and logging for attributes containing both date and time<br>Default: <b>M/d/yyyy h:mm a</b><br><i>EG: 7/12/2026 9:00 AM, 12/7/2026 09:01, 2026/07/12 09:02, 1783859756</i>", defaultValue: "1", required: true
        input name: "DateForm", type: "enum", title: "Display Format - Date Only Attributes", options: ["1": "M/d/yyyy", "3": "MM/dd/yyyy", "5": "d/M/yyyy", "7": "dd/MM/yyyy", "9": "yyyy/MM/dd", "10": "Unix, UTC (native)"], description: "Choice of date format used in tiles and logging for attribute names containing ONLY date<br>Default: <b>M/d/yyyy</b><br><i>EG: 7/12/2026, 12/7/2026, 2026/07/12, 1783859756</i>", defaultValue: "1", required: true
        input name: "TimeForm", type: "enum", title: "Display Format - Time Only Attributes", options: ["1": "h:mm a", "2": "HH:mm", "10": "Unix, UTC (native)"], description: "Choice of time format used in tiles and logging for attribute names containing ONLY time<br>Default: <b>h:mm a</b><br><i>EG: 9:00 AM, 13:00, 1783859756</i>", defaultValue: "1", required: true

        // Display Unit Selectors
        input name: "pressureUnit", type: "enum", title: "Display Unit - Barometric Pressure", options: ["hPa": "Hectopascals (hPa)", "inHg": "Inches of Mercury (inHg)", "kPa": "Kilopascals (kPa)", "mb": "Millibar (mb)", "mmHg": "Millimeters of Mercury (mmHg)", "none": "None (No Unit Suffix)"], description: "Choice of barometer unit used in tiles and logging<br>Default: <b>Inches of Mercury (inHg)</b>", defaultValue: "inHg", required: true
        input name: "humidityUnit", type: "enum", title: "Display Unit - Humidity", options: ["%": "Percent (%)", "%RH": "Percent RH (%RH)", "g/m³": "Absolute Humidity (g/m³)", "g/kg³": "Mixing Ratio (g/kg³)", "none": "None (No Unit Suffix)"], description: "Choice of humidity unit formatting used in tiles and logging<br>Default: <b>Humidity (%)</b>", defaultValue: "%", required: true
        input name: "illuminanceUnit", type: "enum", title: "Display Unit - Illuminance", options: ["lx": "Lux (lx)", "fc": "Foot-candle (fc)", "ph": "Phot (ph)", "none": "None (No Unit Suffix)"], description: "Choice of illuminance unit used in tiles and logging<br>Default: <b>Lux (lx)</b>", defaultValue: "lx", required: true
        input name: "precipUnit", type: "enum", title: "Display Unit - Precipitation Rate", options: ["mmHr": "Millimeters per Hour (mmHr)", "inHr": "Inches per Hour (inHr)", "none": "None (No Unit Suffix)"], description: "Choice of precipitation rate unit formatting used in short-term metrics and logging<br>Default: <b>Inches per Hour (inHr)</b>", defaultValue: "inHr", required: true
        input name: "precipAccumUnit", type: "enum", title: "Display Unit - Precipitation Accumulation Depth", options: ["\"": "Inches (\")", "in": "Inches (in)", "mm": "Millimeters (mm)", "none": "None (No Unit Suffix)"], description: "Choice of unit formatting for total accumulated precipitation depth metrics<br>Default: <b>Inches (\")</b>", defaultValue: "\"", required: true
        input name: "temperatureUnit", type: "enum", title: "Display Unit - Temperature", options: ["°F": "Fahrenheit (°F)", "°C": "Celsius (°C)", "K": "Kelvin (K)", "none": "None (No Unit Suffix)"], description: "Choice of temperature unit formatting used in tiles and logging<br>Default: <b>Fahrenheit (°F)</b>", defaultValue: "°F", required: true
        input name: "visibilityUnit", type: "enum", title: "Display Unit - Visibility Distance", options: ["m": "Meters (m)", "miles": "Miles (miles)", "ft": "Feet (ft)", "km": "Kilometers (km)", "none": "None (No Unit Suffix)"], description: "Choice of visibility distance unit used in tiles and logging<br>Default: <b>Miles (miles)</b>", defaultValue: "miles", required: true
        input name: "windSpeedUnit", type: "enum", title: "Display Unit - Wind Speed", options: ["mph": "Miles per Hour (mph)", "kmh": "Kilometers per Hour (km/h)", "kt": "Knots (kt)", "ms": "Meters per Second (m/s)", "none": "None (No Unit Suffix)"], description: "Choice of wind speed unit used in tiles and logging<br>Default: <b>Miles per Hour (mph)</b>", defaultValue: "mph", required: true

        // Polling Option Dropdown Menu
        input name: "dayInterval", type: "enum", title: "Polling - Daytime Interval", options: ["manual": "Manual Only (via pollOWM command)", "15": "15 Minutes", "30": "30 Minutes", "60": "1 Hour", "180": "3 Hours"], description: "Polling frequency to OWM during daytime (between sunrise and sunset)<br>Default: <b>30 Minutes</b>", defaultValue: "30", required: true
        input name: "nightInterval", type: "enum", title: "Polling - Nighttime Interval", options: ["manual": "Manual Only (via pollOWM command)", "15": "15 Minutes", "30": "30 Minutes", "60": "1 Hour", "180": "3 Hours"], description: "Polling frequency of OWM during nighttime (between sunset and sunrise)<br>Default: <b>1 Hour</b>", defaultValue: "60", required: true

		// Tile Options
        input name: "tileBaseFontSizeEm", type: "decimal", title: "Tile - Base Font size (.em)", description: "Configure base font scale multiplier in .em (Range: 0.1 - 5.0)<br>Default: <b>1.0</b>", defaultValue: 1.0, range: "0.1..5.0", required: true
        input name: "displayTileMoonPhaseSVGEnable", type: "bool", title: "Tile - SVG or PNG image use in Moon Phase Tile", description: "Choice of Moon Phase Tile image type. Enabled uses SVG, disabled uses PNG<br>Default: <b>ON</b>", defaultValue: true, required: true
        input name: "debugTileEnable", type: "bool", title: "Tile - Enable Tile Debug Info", description: "Enable to embed character count string on tiles<br>Default: <b>Off</b>", defaultValue: false, required: true

        // Independent Logging Switches
        input name: "logInfoEnable", type: "bool", title: "Logging - Enable Info Logging", description: "Enable to output normal activity to log<br>Default: <b>On</b>", defaultValue: true, required: true
        input name: "logErrorEnable", type: "bool", title: "Logging - Enable Error Logging", description: "Enable to output error activity to log<br>Default: <b>On</b>", defaultValue: true, required: true
        input name: "logWarnEnable", type: "bool", title: "Logging - Enable Warning Logging", description: "Enable to output warning activity to log<br>Default: <b>On</b>", defaultValue: true, required: true
        input name: "logDebugEnable", type: "bool", title: "Logging - Enable Debug Logging", description: "Enable to output debugging activity to log<br>Default: <b>Off</b><br>(Is turned on for 30 minutes after Initialized or first installed)", defaultValue: false, required: true
        input name: "logTraceEnable", type: "bool", title: "Logging - Enable Trace Logging", description: "Enable to output tracing activity to log<br>Default: <b>Off</b>", defaultValue: false, required: true
        input name: "aPIKeyExposedEnable", type: "bool", title: "Logging - Expose API Key In Logging?", description: "Enable to show API Key value in log outputs<br>Default: <b>Off</b>", defaultValue: false, required: true
    }
}

def installed() {
    logInfo "Driver Installed. Turning on initial debug logging for 30 minutes."
    device.updateSetting("logDebugEnable", [type: "bool", value: true])

    // Only apply defaults when a preference is genuinely unset, and publish actual active settings
    syncUnitPreferencesAndAttributes(true)

    initialize()
}

def updated() {
    logInfo "Preferences updated. Running initialization ..."
    
	if (state.sunAltitude != null) {
		state.currentSunAltitude = state.sunAltitude
		state.remove("sunAltitude")
	}

    // Preserve user settings; resolve base paths dynamically on use
    state.iconBasePath = calcIconBasePath(settings.altIconLoc)
    state.moonPhaseImagePath = calcMoonPhaseImagePath(settings.altMoonPhaseImagePath)
    state.windDirectionImagePath = calcWinDirImagePath(settings.altWindDirectionImageLoc)
    
    // Detect which measurement preferences changed since last applied state
    Map previousUnits = (state.appliedUnits instanceof Map) ? state.appliedUnits : [:]
    Map currentUnits = getActiveUnitPrefs()
    Set changedPrefs = [] as Set
    currentUnits.each { k, v ->
        if (previousUnits[k] != null && previousUnits[k] != v) {
            changedPrefs.add(k)
        }
    }

    // Synchronize all custom unit attributes with current preferences
    syncUnitPreferencesAndAttributes(false)

    // Never publish existing numerical values with new unit metadata unless recalculated from raw data
    Map savedPayload = (state.lastOwmPayload instanceof Map) ? state.lastOwmPayload : null
    if (savedPayload && savedPayload.current instanceof Map && !savedPayload.current.isEmpty()) {
        logDebug "Recalculating unit-dependent measurements from retained raw API payload..."
        sendOWMData(
            savedPayload.current ?: [:],
            savedPayload.today ?: [:],
            savedPayload.tom ?: [:],
            savedPayload.tda ?: [:]
        )
    } else if (!changedPrefs.isEmpty()) {
        logDebug "No retained raw API payload available; clearing stale attributes for changed unit preferences: ${changedPrefs}"
        clearStaleUnitAttributes(changedPrefs)
    }

    if (device.currentValue("ultravioletIndex") == null) {
        sendIfChanged(name: "ultravioletIndex", value: 0)
    }

    ["todayMoonPhaseText", "tomMoonPhaseText", "tdaMoonPhaseText"].each {
        if (device.currentValue(it) == null) sendIfChanged(name: it, value: "--")
    }

    state.lastOverrideCity = null
    state.lastOverrideLatitude = null
    state.lastOverrideLongitude = null
    state.usedCity = null

    initialize()
    
    // Refresh image URLs, safe text attributes, and dashboard tiles immediately on preference change
    refreshImageUrlsAndTiles()
}

private Map getActiveUnitPrefs() {
    return [
        "humidityUnit": settings.humidityUnit ?: "%",
        "pressureUnit": settings.pressureUnit ?: "inHg",
        "illuminanceUnit": settings.illuminanceUnit ?: "lx",
        "temperatureUnit": settings.temperatureUnit ?: "°F",
        "windSpeedUnit": settings.windSpeedUnit ?: "mph",
        "precipUnit": settings.precipUnit ?: "inHr",
        "precipAccumUnit": settings.precipAccumUnit ?: "\"",
        "visibilityUnit": settings.visibilityUnit ?: "miles"
    ]
}

private void syncUnitPreferencesAndAttributes(boolean setMissingDefaults = false) {
    Map defaultUnits = [
        "humidityUnit": "%",
        "pressureUnit": "inHg",
        "illuminanceUnit": "lx",
        "temperatureUnit": "°F",
        "windSpeedUnit": "mph",
        "precipUnit": "inHr",
        "precipAccumUnit": "\"",
        "visibilityUnit": "miles"
    ]
    Set publishedUnitAttrs = ["humidityUnit", "pressureUnit", "illuminanceUnit", "temperatureUnit", "windSpeedUnit"] as Set
    Map activeSnapshot = [:]

    defaultUnits.each { k, defaultVal ->
        def currentVal = settings[k]
        if (currentVal == null || currentVal.toString().trim() == "") {
            if (setMissingDefaults) {
                device.updateSetting(k, [type: "enum", value: defaultVal])
            }
            currentVal = defaultVal
        }
        activeSnapshot[k] = currentVal.toString()
        if (publishedUnitAttrs.contains(k)) {
            String displayAttrVal = (k == "windSpeedUnit") ? getWindUnitDisplayLabel(currentVal.toString()) : currentVal.toString()
            sendIfChanged(name: k, value: displayAttrVal)
        }
    }
    state.appliedUnits = activeSnapshot
}

private void clearStaleUnitAttributes(Set changedPrefs) {
    if (changedPrefs.contains("temperatureUnit")) {
        [
            "currentTemperature", "currentFeelsLike", "currentDewPoint",
            "todayTempMin", "todayTempNight", "todayTempMax", "todayTempEve", "todayTempMorn", "todayTempDay",
            "todayFeelsLikeDay", "todayFeelsLikeNight", "todayFeelsLikeEve", "todayFeelsLikeMorn", "todayDewPoint",
            "tomTempMin", "tomTempNight", "tomTempMax", "tomTempEve", "tomTempMorn", "tomTempDay",
            "tomFeelsLikeDay", "tomFeelsLikeNight", "tomFeelsLikeEve", "tomFeelsLikeMorn", "tomDewPoint",
            "tdaTempMin", "tdaTempNight", "tdaTempMax", "tdaTempEve", "tdaTempMorn", "tdaTempDay",
            "tdaFeelsLikeDay", "tdaFeelsLikeNight", "tdaFeelsLikeEve", "tdaFeelsLikeMorn", "tdaDewPoint"
        ].each { device.deleteCurrentState(it) }
        device.deleteCurrentState("temperature")
        sendIfChanged(name: "currentTemperatureText", value: "--")
    }
    if (changedPrefs.contains("pressureUnit")) {
        ["currentPressure", "todayPressure", "tomPressure", "tdaPressure"].each { device.deleteCurrentState(it) }
        device.deleteCurrentState("pressure")
        sendIfChanged(name: "currentPressureText", value: "--")
    }
    if (changedPrefs.contains("humidityUnit") || changedPrefs.contains("temperatureUnit") || changedPrefs.contains("pressureUnit")) {
        String hUnit = settings.humidityUnit ?: "%"
        if (changedPrefs.contains("humidityUnit") || (hUnit in ["g/m³", "g/kg³"])) {
            ["currentHumidity", "todayHumidity", "tomHumidity", "tdaHumidity"].each { device.deleteCurrentState(it) }
            device.deleteCurrentState("humidity")
            sendIfChanged(name: "currentHumidityText", value: "--")
        }
    }
    if (changedPrefs.contains("windSpeedUnit")) {
        [
            "currentWindSpeed", "currentWindGust",
            "todayWindSpeed", "todayWindGust",
            "tomWindSpeed", "tomWindGust",
            "tdaWindSpeed", "tdaWindGust"
        ].each { device.deleteCurrentState(it) }
        ["current", "today", "tom", "tda"].each { prefix ->
            sendIfChanged(name: "${prefix}WindSpeedText", value: "--")
            sendIfChanged(name: "${prefix}WindSpeedDescText", value: "Unknown")
        }
        sendIfChanged(name: "currentWindSummaryText", value: "--")
    }
    if (changedPrefs.contains("illuminanceUnit")) {
        device.deleteCurrentState("currentIlluminance")
        device.deleteCurrentState("illuminance")
        sendIfChanged(name: "currentIlluminanceText", value: "--")
    }
    if (changedPrefs.contains("visibilityUnit")) {
        device.deleteCurrentState("currentVisibility")
        sendIfChanged(name: "currentVisibilityText", value: "--")
    }
    if (changedPrefs.contains("precipUnit")) {
        ["precipNextHrCurrentRate", "precipNextHrPeakRate"].each { device.deleteCurrentState(it) }
        sendIfChanged(name: "precipNextHrCurrentRateText", value: "--")
        sendIfChanged(name: "precipNextHrPeakRateText", value: "--")
    }
    if (changedPrefs.contains("precipAccumUnit")) {
        ["currentRainfall", "currentSnowfall", "todayRain", "todaySnow", "tomRain", "tomSnow", "tdaRain", "tdaSnow", "precipNextHrAccumulation"].each {
            device.deleteCurrentState(it)
        }
        sendIfChanged(name: "currentRainfallText", value: "--")
        sendIfChanged(name: "currentSnowfallText", value: "--")
        sendIfChanged(name: "precipNextHrAccumulationText", value: "--")
    }
}

def initialize() {
    logDebug "Clearing all scheduled jobs ..."
    unschedule()
    logInfo "Initializing driver ..."
  
    if (logDebugEnable == true) {
        runIn(1800, "disableDebugLogging")
    }

    state.iconBasePath = calcIconBasePath(settings.altIconLoc)
    state.moonPhaseImagePath = calcMoonPhaseImagePath(settings.altMoonPhaseImagePath)
    state.windDirectionImagePath = calcWinDirImagePath(settings.altWindDirectionImageLoc)

    state.isInitializing = true
    runIn(1, "scheduledPoll")
}

void clearAllDriverStates() {
    logInfo "Clearing all driver states..."
    state.clear()
    logInfo "All states have been cleared."
}

void clearAllAttributes() {
    logInfo "Clearing all attributes..."
    device.properties.supportedAttributes.each { device.deleteCurrentState("$it") }
    logInfo "All attributes have been cleared."
}

void clearAllSchedules() {
    logInfo "Clearing all scheduled jobs (including orphaned schedules)..."
    unschedule()
    logInfo "All scheduled jobs have been successfully cleared."
}

def scheduledPoll() {
    logDebug "Scheduled background poll sequence initiated."
    pollOWM("schedule")
}

def refresh() {
    logDebug "Refresh triggered via schedule or button press."
    
    if (!apiKey) {
        logWarn "Execution halted: API Key entry is missing!"
        return
    }
    
    pollOWM("refresh")
}

void scheduledTextValue(List dataList) {
    long deferredStartedNs = now()
    owmRuntimeMetrics = [active: true, checks: 0L, checkAttributes: [:], events: 0L, attributes: [:],
        weatherChecks: 0L, weatherEvents: 0L, tileChecks: 0L, tileEvents: 0L,
        tileSuppressions: 0L, tileGenerations: 0L, tileGenerationMs: 0L]
    logDebug "Unpacking scheduled calcTextValue safely..."
    if (dataList && dataList.size() >= 9) {
        Map currentData = dataList[5] instanceof Map ? dataList[5] : [:]
        Map todayData   = dataList[6] instanceof Map ? dataList[6] : [:]
        Map tomData     = dataList[7] instanceof Map ? dataList[7] : [:]
        Map tdaData     = dataList[8] instanceof Map ? dataList[8] : [:]

        calcTextValue(
            dataList[0] != null ? dataList[0].toBigDecimal() : null,
            dataList[1] != null ? dataList[1].toBigDecimal() : null,
            dataList[2] != null ? dataList[2].toBigDecimal() : null,
            dataList[3] != null ? dataList[3].toBigDecimal() : null,
            dataList[4] != null ? dataList[4].toBigDecimal() : null,
            currentData,
            todayData,
            tomData,
            tdaData
        )
        
        calcMoonPhaseValue(todayData, tomData, tdaData)
        calcMoonPhaseSvgImage(todayData, tomData, tdaData)
        
        generateTiles(currentData, todayData, tomData, tdaData)
    } else {
        logWarn "Scheduled calcTextValue skipped: Argument list was incomplete."
    }
    long deferredMs = (long)(now() - deferredStartedNs)
    owmRuntimeMetrics.active = false
    Map priorDiag = (state.owmDiagnostics instanceof Map) ? state.owmDiagnostics : [:]
    String todayKey = new Date().format("yyyy-MM-dd", location?.timeZone ?: TimeZone.getDefault())
    long deferredToday = ((priorDiag.dayKey == todayKey ? (priorDiag.deferredEventsToday ?: 0L) : 0L) as long) + (owmRuntimeMetrics.events ?: 0L)
    state.owmDiagnostics = priorDiag + [
        dayKey: todayKey,
        deferredEventsToday: deferredToday,
        lastDeferredDurationMs: deferredMs,
        lastDeferredAttributeChecks: (owmRuntimeMetrics.checks ?: 0L),
        lastDeferredEvents: (owmRuntimeMetrics.events ?: 0L),
        lastDeferredWeatherEvents: (owmRuntimeMetrics.weatherEvents ?: 0L),
        lastDeferredTileEvents: (owmRuntimeMetrics.tileEvents ?: 0L),
        lastDeferredTileChecks: (owmRuntimeMetrics.tileChecks ?: 0L),
        lastDeferredTileSuppressions: (owmRuntimeMetrics.tileSuppressions ?: 0L),
        lastDeferredTileGenerations: (owmRuntimeMetrics.tileGenerations ?: 0L),
        lastDeferredTileGenerationMs: (owmRuntimeMetrics.tileGenerationMs ?: 0L),
        lastDeferredTileGenerationLastMs: (owmRuntimeMetrics.lastTileGenerationMs ?: 0L),
        lastDeferredEventCountsByAttribute: (owmRuntimeMetrics.attributes ?: [:]).take(12)
    ]
    logDebug "OWM deferred initialization diagnostics: duration=${deferredMs}ms, changedEvents=${owmRuntimeMetrics.events ?: 0}, deferredEventsToday=${deferredToday}, attributes=${owmRuntimeMetrics.attributes ?: [:]}"
    logDebug "OWM deferred event split: weatherEvents=${owmRuntimeMetrics.weatherEvents ?: 0}, tileEvents=${owmRuntimeMetrics.tileEvents ?: 0}, tileChecks=${owmRuntimeMetrics.tileChecks ?: 0}, unchangedTileSuppressions=${owmRuntimeMetrics.tileSuppressions ?: 0}"
    logDebug "OWM deferred tile workload: generations=${owmRuntimeMetrics.tileGenerations ?: 0}, totalDuration=${owmRuntimeMetrics.tileGenerationMs ?: 0}ms, lastDuration=${owmRuntimeMetrics.lastTileGenerationMs ?: 0}ms"
}

def pollOWM(String type = "manual") {
    long pollStartedNs = now()
    owmRuntimeMetrics = [active: true, checks: 0L, checkAttributes: [:], events: 0L, attributes: [:],
        weatherChecks: 0L, weatherEvents: 0L, tileChecks: 0L, tileEvents: 0L,
        tileSuppressions: 0L, tileGenerations: 0L, tileGenerationMs: 0L,
        geoMs: 0L, apiMs: 0L, parseMs: 0L]
    String pollType = type ?: "manual"
    String pollOutcome = "incomplete"

    try {
        switch(pollType) {
            case "refresh": logInfo "pollOWM run on manual Refresh"; break
            case "schedule": logInfo "polling OpenWeatherMaps API on schedule"; break
            case "manual":
            default: logInfo "PollOWM run manually"; break
        }

        logDebug "pollOWM triggered. Evaluating location coordinates..."
        long geoStartedNs = now()
        calcLonLatCityState()
        owmRuntimeMetrics.geoMs = (long)(now() - geoStartedNs)

        if(state.usedLatitude == null || state.usedLongitude == null) {
            logWarn "pollOWM aborted: Valid coordinates are missing (Lat: ${state.usedLatitude}, Lon: ${state.usedLongitude})"
            pollOutcome = "aborted - missing coordinates"
            return
        }

        BigDecimal currentSunAlt = calcSunPosition()
        calcMoonPosition()
        calcBetwixtState(currentSunAlt)
        calcIsDayState(currentSunAlt)

        state.iconBasePath = calcIconBasePath(settings.altIconLoc)
        state.moonPhaseImagePath = calcMoonPhaseImagePath(settings.altMoonPhaseImagePath)
        state.windDirectionImagePath = calcWinDirImagePath(settings.altWindDirectionImageLoc)

        long apiStartedNs = now()
        pollOWMAPI()
        owmRuntimeMetrics.apiMs = (long)(now() - apiStartedNs)
        pollOutcome = "completed"
    } catch (Exception e) {
        pollOutcome = "failed"
        throw e
    } finally {
        long totalMs = (long)(now() - pollStartedNs)
        Map counts = (owmRuntimeMetrics.attributes instanceof Map) ? owmRuntimeMetrics.attributes : [:]
        Map sortedCounts = counts.sort { a, b -> (b.value <=> a.value) ?: (a.key <=> b.key) }
        Map prior = (state.owmDiagnostics instanceof Map) ? state.owmDiagnostics : [:]
        String todayKey = new Date().format("yyyy-MM-dd", location?.timeZone ?: TimeZone.getDefault())
        boolean sameDay = (prior.dayKey == todayKey)
        long todayEvents = (sameDay ? (prior.eventsToday ?: 0L) : 0L) + (owmRuntimeMetrics.events ?: 0L)
        long todayPolls = (sameDay ? (prior.pollsToday ?: 0L) : 0L) + 1L
        long maxDuration = Math.max((sameDay ? (prior.maxPollDurationMs ?: 0L) : 0L) as long, totalMs)

        state.owmDiagnostics = [
            dayKey: todayKey,
            pollsToday: todayPolls,
            pollEventsToday: todayEvents,
            lastPollAt: new Date().format("yyyy-MM-dd HH:mm:ss", location?.timeZone ?: TimeZone.getDefault()),
            lastPollType: pollType,
            lastPollDurationMs: totalMs,
            maxPollDurationMs: maxDuration,
            lastPollAttributeChecks: (owmRuntimeMetrics.checks ?: 0L),
            lastPollEvents: (owmRuntimeMetrics.events ?: 0L),
            lastPollWeatherEvents: (owmRuntimeMetrics.weatherEvents ?: 0L),
            lastPollTileEvents: (owmRuntimeMetrics.tileEvents ?: 0L),
            lastPollTileChecks: (owmRuntimeMetrics.tileChecks ?: 0L),
            lastPollTileSuppressions: (owmRuntimeMetrics.tileSuppressions ?: 0L),
            lastPollTileGenerations: (owmRuntimeMetrics.tileGenerations ?: 0L),
            lastPollTileGenerationMs: (owmRuntimeMetrics.tileGenerationMs ?: 0L),
            lastPollTileGenerationLastMs: (owmRuntimeMetrics.lastTileGenerationMs ?: 0L),
            lastPollAttributeChecksByAttribute: (owmRuntimeMetrics.checkAttributes ?: [:]).sort { a, b -> (b.value <=> a.value) ?: (a.key <=> b.key) }.take(12),
            lastGeoDurationMs: (owmRuntimeMetrics.geoMs ?: 0L),
            lastApiAndParseDurationMs: (owmRuntimeMetrics.apiMs ?: 0L),
            lastParseDurationMs: (owmRuntimeMetrics.parseMs ?: 0L),
            lastEventCountsByAttribute: sortedCounts.take(12).collectEntries { k, v -> [(k.toString()): (v as long)] }
        ]
        owmRuntimeMetrics.active = false
        logDebug "OWM poll diagnostics: total=${totalMs}ms, geo=${owmRuntimeMetrics.geoMs ?: 0}ms, API+parse=${owmRuntimeMetrics.apiMs ?: 0}ms, parse=${owmRuntimeMetrics.parseMs ?: 0}ms, attributeChecks=${owmRuntimeMetrics.checks ?: 0}, changedEvents=${owmRuntimeMetrics.events ?: 0}, pollEventsToday=${todayEvents}, pollsToday=${todayPolls}, topAttributes=${sortedCounts.take(8)}"
        logDebug "OWM poll event split: weatherEvents=${owmRuntimeMetrics.weatherEvents ?: 0}, tileEvents=${owmRuntimeMetrics.tileEvents ?: 0}, tileChecks=${owmRuntimeMetrics.tileChecks ?: 0}, unchangedTileSuppressions=${owmRuntimeMetrics.tileSuppressions ?: 0}"
        logDebug "OWM tile workload: generations=${owmRuntimeMetrics.tileGenerations ?: 0}, totalDuration=${owmRuntimeMetrics.tileGenerationMs ?: 0}ms, lastDuration=${owmRuntimeMetrics.lastTileGenerationMs ?: 0}ms"
        if (pollType == "schedule") {
            logInfo "Polling schedule complete: outcome=${pollOutcome}, duration=${totalMs}ms."
        }
    }
}

private void updateDynamicSchedules(long sunriseEpoch, long sunsetEpoch) {
    unschedule("scheduledPoll")

    if (dayInterval == "manual" && nightInterval == "manual") {
        logInfo "Both daytime and nighttime polling are set to MANUAL. Dynamic scheduling skipped."
        return
    }

    long nowTime = now() / 1000L
    boolean isDay = (nowTime >= sunriseEpoch && nowTime < sunsetEpoch)
    String currentInterval = isDay ? dayInterval : nightInterval

    int delaySeconds = 0

    if (currentInterval == "manual") {
        if (isDay) {
            delaySeconds = (int)(sunsetEpoch - nowTime) + 300
            logDebug "Daytime polling is MANUAL. Scheduling next poll at sunset (+5 mins) in ${delaySeconds} seconds."
        } else {
            long nextSunrise = (nowTime >= sunriseEpoch) ? (sunriseEpoch + 86400) : sunriseEpoch
            delaySeconds = (int)(nextSunrise - nowTime) + 300
            logDebug "Nighttime polling is MANUAL. Scheduling next poll at sunrise (+5 mins) in ${delaySeconds} seconds."
        }
    } else {
        int intervalMinutes = (currentInterval && currentInterval.isInteger()) ? currentInterval.toInteger() : 30
        delaySeconds = intervalMinutes * 60

        // Short-circuit timer if Daybreak or Sunset boundary happens BEFORE the standard interval
        if (isDay) {
            long secondsToSunset = (sunsetEpoch - nowTime) + 300
            if (secondsToSunset > 0 && secondsToSunset < delaySeconds) {
                delaySeconds = (int)secondsToSunset
                logDebug "Night transition occurs before next interval. Scheduling poll 5 minutes after sunset in ${delaySeconds} seconds."
            }
        } else {
            long nextSunrise = (nowTime >= sunriseEpoch) ? (sunriseEpoch + 86400) : sunriseEpoch
            long secondsToSunrise = (nextSunrise - nowTime) + 300
            if (secondsToSunrise > 0 && secondsToSunrise < delaySeconds) {
                delaySeconds = (int)secondsToSunrise
                logDebug "Daybreak transition occurs before next interval. Scheduling poll 5 minutes after sunrise in ${delaySeconds} seconds."
            }
        }
    }

    if (delaySeconds <= 0) delaySeconds = 1800
    runIn(delaySeconds, "scheduledPoll", [overwrite: true])
}

private BigDecimal getValidTileBaseFontScale() {
    if (settings.tileBaseFontSizeEm == null) return 1.0
    try {
        double rawVal = settings.tileBaseFontSizeEm.toDouble()
        double clampedVal = Math.max(0.1d, Math.min(5.0d, rawVal))
        return BigDecimal.valueOf(clampedVal).setScale(2, java.math.RoundingMode.HALF_UP)
    } catch (Exception e) {
        logWarn "Invalid numeric format for tileBaseFontSizeEm ('${settings.tileBaseFontSizeEm}'). Defaulting font scale to 1.0"
        return 1.0
    }
}

/**
 * Capitalizes the first letter of each word in a string cleanly.
 * Handles null/empty inputs and multi-word strings safely.
 */
private String capitalizeWords(String text) {
    if (!text) return ""
    return text.tokenize(' ').collect { word ->
        word.length() > 1 ? word.substring(0, 1).toUpperCase() + word.substring(1) : word.toUpperCase()
    }.join(' ')
}

// ----------------- CENTRALIZED UNIT LABEL HELPERS

private String getTempSuffix() {
    String raw = settings.temperatureUnit ?: "°F"
    return (raw == "none") ? "" : raw
}

private String getPressureSuffix() {
    String raw = settings.pressureUnit ?: "inHg"
    return (raw == "none") ? "" : raw
}

private String getWindUnitDisplayLabel(String rawUnit = null) {
    String u = rawUnit ?: (settings.windSpeedUnit ?: "mph")
    switch (u) {
        case "mph":  return "mph"
        case "kmh":  return "km/h"
        case "kt":   return "kt"
        case "ms":   return "m/s"
        case "none": return "none"
        default:     return u
    }
}

private String getWindSuffix() {
    String raw = settings.windSpeedUnit ?: "mph"
    if (raw == "none") return ""
    return getWindUnitDisplayLabel(raw)
}

private String getHumiditySuffix() {
    String raw = settings.humidityUnit ?: "%"
    return (raw == "none") ? "" : raw
}

private String getIlluminanceSuffix() {
    String raw = settings.illuminanceUnit ?: "lx"
    return (raw == "none") ? "" : raw
}

private String getVisibilitySuffix() {
    String raw = settings.visibilityUnit ?: "miles"
    return (raw == "none") ? "" : raw
}

private String getCapabilityUnit(String rawPrefUnit) {
    if (!rawPrefUnit || rawPrefUnit == "none") return null
    if (rawPrefUnit == "kmh") return "km/h"
    if (rawPrefUnit == "ms") return "m/s"
    return rawPrefUnit
}

void generateTiles(Map currentData = [:], Map todayData = [:], Map tomData = [:], Map tdaData = [:]) {
    long tileStartedAt = now()
    if (owmRuntimeMetrics?.active == true) {
        owmRuntimeMetrics.tileGenerations = ((owmRuntimeMetrics.tileGenerations ?: 0L) as long) + 1L
    }
    String tUnit = getTempSuffix()
    String wUnit = getWindSuffix()
    String hUnit = getHumiditySuffix()
    String cityName = state.usedCity ?: "Local Area"
    TimeZone tz = location?.timeZone ?: TimeZone.getDefault()
    BigDecimal tileBaseFontScale = getValidTileBaseFontScale()
    
    // The badge reports the exact character count of the tile HTML before the badge is appended.
    // The badge itself is deliberately excluded from the reported length.
    def tileDebugBadge = { int pureTileLen ->
        return "<div style='position:absolute;top:.1em;right:.2em;font-size:.6em;color:#fff;background:#000a;padding:.1em .2em;border-radius:.2em;z-index:99;'>Len:${pureTileLen}</div>"
    }
    def appendTileDebug = { String bodyHtml ->
        if (settings.debugTileEnable != true) return bodyHtml
        int pureTileLen = bodyHtml.length()
        return bodyHtml + tileDebugBadge(pureTileLen)
    }

	// SECTION 1: currentTile
    def temp, cond, hi, lo, hum, wind, currentIconUrl, feelsLike

    if (currentData && todayData) {
        temp      = currentData.temp != null ? convertKelvin(currentData.temp) : "--"
        feelsLike = currentData.feels_like != null ? convertKelvin(currentData.feels_like) : "--"
        cond      = (currentData.weather && currentData.weather[0]) ? currentData.weather[0].description : "--"
        hi        = todayData.temp?.max != null ? convertKelvin(todayData.temp.max) : "--"
        lo        = todayData.temp?.min != null ? convertKelvin(todayData.temp.min) : "--"
        hum       = currentData.humidity != null ? convertHumidity(currentData.humidity, currentData.temp, currentData.pressure) : "--"
        wind      = currentData.wind_speed != null ? convertWindSpeed(currentData.wind_speed) : "--"
    } else {
        def curT = device.currentValue("currentTemperature")
        def curFL = device.currentValue("currentFeelsLike")
        def curHi = device.currentValue("todayTempMax")
        def curLo = device.currentValue("todayTempMin")
        def curH = device.currentValue("currentHumidity")
        def curW = device.currentValue("currentWindSpeed")

        temp      = (curT != null) ? curT : "--"
        feelsLike = (curFL != null) ? curFL : "--"
        cond      = device.currentValue("currentConditionTypeDesc") ?: "--"
        hi        = (curHi != null) ? curHi : "--"
        lo        = (curLo != null) ? curLo : "--"
        hum       = (curH != null) ? curH : "--"
        wind      = (curW != null) ? curW : "--"
    }

    // Capitalize display string in Groovy before inserting into HTML
    cond = capitalizeWords(cond?.toString())

    currentIconUrl = device.currentValue("currentConditionAltImage")
    if (!currentIconUrl && currentData && currentData.weather && currentData.weather[0]) {
        Integer code = currentData.weather[0].id != null ? currentData.weather[0].id.toInteger() : 0
        String omiIcon = currentData.weather[0].icon ?: "01d"
        currentIconUrl = constructConditionIconUrl(code, omiIcon, "current")
    } else if (!currentIconUrl) {
        String imgName = device.currentValue("currentConditionImageName")?.toString() ?: "01d.png"
        String basePath = state.iconBasePath ?: calcIconBasePath(settings.altIconLoc)
        currentIconUrl = appendFilenameToUrl(basePath, imgName)
    }

    // Decoupled from altIconsEnable: display wind direction image whenever a valid image URL exists
    String windIconDisplay = "💨"
    String windIconUrl = device.currentValue("currentWindDirImageUrl") ?: ""
    if (windIconUrl != "") {
        windIconDisplay = "<img src='${windIconUrl}'>"
    }

    String sT  = (temp instanceof BigDecimal) ? temp.setScale(0, java.math.RoundingMode.HALF_UP) : temp
    String sFL = (feelsLike instanceof BigDecimal) ? feelsLike.setScale(0, java.math.RoundingMode.HALF_UP) : feelsLike
    String sH  = (hi instanceof BigDecimal) ? hi.setScale(0, java.math.RoundingMode.HALF_UP) : hi
    String sL  = (lo instanceof BigDecimal) ? lo.setScale(0, java.math.RoundingMode.HALF_UP) : lo
    String sW  = (wind instanceof BigDecimal) ? wind.setScale(0, java.math.RoundingMode.HALF_UP) : wind

    String tDisplaySuffix = (sT == "--") ? "" : tUnit
    String flDisplaySuffix = (sFL == "--") ? "" : tUnit
    String hiDisplaySuffix = (sH == "--") ? "" : tUnit
    String loDisplaySuffix = (sL == "--") ? "" : tUnit
    String humTileSuffix = (hum == "--") ? "" : ((hUnit in ["g/m³", "g/kg³"]) ? " ${hUnit}" : hUnit)
    String windTileSuffix = (sW == "--" || wUnit == "") ? "" : " ${wUnit}"

    String currentBodyHtml = "<style>.z{container-type:inline-size;width:100%;height:100%;display:flex;flex-direction:column;justify-content:space-around;align-items:center;text-align:center;font-size:${tileBaseFontScale}em;line-height:1.1}.q{font-size:1.15em;font-weight:bold}.w{display:flex;align-items:center;justify-content:center;gap:.1em}.w img{width:3em;height:3em;object-fit:contain}.n{font-size:2em;font-weight:bold}.f{font-size:.85em}.h{font-size:1.05em}.b img{height:1em;vertical-align:middle}@container (min-width:20em){.w img{width:4.5em;height:4.5em}.n{font-size:3em}.f{font-size:1.1em}.r{font-size:1.8em}.h{font-size:1.65em}.b{font-size:1.5em}}</style>" +
    "<div class='z'><div class='q'>Currently in ${cityName}</div><div class='w'><img src='${currentIconUrl}'><span class='n'>${sT}${tDisplaySuffix}</span></div><div class='f'>(feels like ${sFL}${flDisplaySuffix})</div><div class='r'>${cond}</div><div class='h'>High: ${sH}${hiDisplaySuffix} Low: ${sL}${loDisplaySuffix}</div><div class='b'>💧 ${hum}${humTileSuffix} &nbsp;|&nbsp; ${windIconDisplay} ${sW}${windTileSuffix}</div></div>"

    sendIfChanged(name: "currentTile", value: appendTileDebug(currentBodyHtml))

	// SECTION 2: 3DayForecastTile
	String day1Name = (tomData && tomData.dt) ? new Date(tomData.dt * 1000L).format("EEE", tz) : "Tom"
	String day2Name = (tdaData && tdaData.dt) ? new Date(tdaData.dt * 1000L).format("EEE", tz) : "TDA"
	String pUnit = (settings.precipAccumUnit == "none" || settings.precipAccumUnit == null) ? "" : settings.precipAccumUnit

	String cIcon = device.currentValue("currentConditionAltImage") ?: ""
	if (!cIcon && currentData && currentData.weather && currentData.weather[0]) {
		Integer code = currentData.weather[0].id != null ? currentData.weather[0].id.toInteger() : 0
		String omiIcon = currentData.weather[0].icon ?: "01d"
		cIcon = constructConditionIconUrl(code, omiIcon, "current")
	}

	def extractPrecipNum = { Map src, String key ->
		if (!src || src[key] == null) return 0.0
		if (src[key] instanceof Map) return src[key]?.getAt("1h")?.toDouble() ?: 0.0
		if (src[key].toString().isNumber()) return src[key].toDouble()
		return 0.0
	}

	def getFcstData = { prefix, Map sourceMap ->
		String iconUrl = device.currentValue("${prefix}ConditionAltImage") ?: ""
		if (!iconUrl && sourceMap && sourceMap.weather && sourceMap.weather[0]) {
			Integer code = sourceMap.weather[0].id != null ? sourceMap.weather[0].id.toInteger() : 0
			String omiIcon = sourceMap.weather[0].icon ?: "01d"
			iconUrl = constructConditionIconUrl(code, omiIcon, prefix)
		}
		String desc = sourceMap.weather ? sourceMap.weather[0].description : (device.currentValue("${prefix}ConditionTypeDesc") ?: "--")
		if (desc && desc != "--") desc = capitalizeWords(desc.toString()).replace(" ", "<br>")

		def storedHi = device.currentValue("${prefix}TempMax")
		def storedLo = device.currentValue("${prefix}TempMin")
		def fHi = sourceMap.temp?.max != null ? convertKelvin(sourceMap.temp.max) : (storedHi != null ? storedHi : "--")
		def fLo = sourceMap.temp?.min != null ? convertKelvin(sourceMap.temp.min) : (storedLo != null ? storedLo : "--")
		def pop = sourceMap.pop != null ? sourceMap.pop : (device.currentValue("${prefix}POP") ?: 0)
		
		// API map values are raw depth values and need conversion. If the API map
		// omits both fields (e.g. generateTiles() is called during an image-path
		// preference refresh), use the already-converted stored display attributes.
		boolean hasRainValue = sourceMap != null && sourceMap.containsKey("rain") && sourceMap.rain != null
		boolean hasSnowValue = sourceMap != null && sourceMap.containsKey("snow") && sourceMap.snow != null
		def rain = extractPrecipNum(sourceMap, "rain")
		def snow = extractPrecipNum(sourceMap, "snow")
		def storedRain = device.currentValue("${prefix}Rain")
		def storedSnow = device.currentValue("${prefix}Snow")
		def precip
		if (hasRainValue || hasSnowValue) {
			precip = (rain > 0) ? convertPrecipDepth(rain) : convertPrecipDepth(snow)
		} else {
			precip = ((storedRain != null && storedRain.toString().isNumber()) ? storedRain.toBigDecimal() : 0) > 0 ? storedRain : storedSnow
		}

		String sHi = (fHi instanceof BigDecimal) ? fHi.setScale(0, java.math.RoundingMode.HALF_UP) : fHi
		String sLo = (fLo instanceof BigDecimal) ? fLo.setScale(0, java.math.RoundingMode.HALF_UP) : fLo
		String hiSfx = (sHi == "--") ? "" : tUnit
		String loSfx = (sLo == "--") ? "" : tUnit
		int popPct = (pop.toBigDecimal() * 100).intValue()
		String precipStr = (precip != null && precip.toBigDecimal() > 0) ? "${precip}${pUnit}" : ""

		return [icon: iconUrl, desc: desc, hi: sHi, lo: sLo, hiSfx: hiSfx, loSfx: loSfx, pop: popPct, precip: precipStr]
	}

	def d0 = getFcstData("today", todayData)
	def d1 = getFcstData("tom", tomData)
	def d2 = getFcstData("tda", tdaData)

	String forecastBodyHtml = "<style>.y{width:100%;height:98%;table-layout:fixed;text-align:center;color:#fff;font-size:.9em;border-spacing:.2em 0;line-height:1.15}.y td{padding:.05em;background:#0247}.y tr:first-child td{background:none}.y tr:nth-child(2){font-size:1.1em}.y img{height:3.2em}</style>" +
    "<table class='y'>" +
    "<tr><td colspan='4'><b>${cityName}</b></td></tr>" +
    "<tr><td>Now</td><td>Today</td><td>${day1Name}</td><td>${day2Name}</td></tr>" +
    "<tr><td><img src='${cIcon}'></td><td><img src='${d0.icon}'></td><td><img src='${d1.icon}'></td><td><img src='${d2.icon}'></td></tr>" +
    "<tr><td>Currently<br><b>${sT}${tDisplaySuffix}</b></td><td>${d0.desc}</td><td>${d1.desc}</td><td>${d2.desc}</td></tr>" +
    "<tr><td>Hi/Lo</td><td><b>${d0.hi}${d0.hiSfx}/${d0.lo}${d0.loSfx}</b></td><td><b>${d1.hi}${d1.hiSfx}/${d1.lo}${d1.loSfx}</b></td><td><b>${d2.hi}${d2.hiSfx}/${d2.lo}${d2.loSfx}</b></td></tr>" +
    "<tr><td>Chance of Rain</td><td>💧${d0.pop}%${d0.precip ? ' ' + d0.precip : ''}</td><td>💧${d1.pop}%${d1.precip ? ' ' + d1.precip : ''}</td><td>💧${d2.pop}%${d2.precip ? ' ' + d2.precip : ''}</td></tr>" +
    "</table>"

	sendIfChanged(name: "3DayForecastTile", value: appendTileDebug(forecastBodyHtml))

	// SECTION 3: currentAlertTile
    String alertActive = device.currentValue("currentAlert") ?: "No active alerts"
    String alertSender = device.currentValue("currentAlertSender") ?: "N/A"
    String alertDescFull = device.currentValue("currentAlertDescFull") ?: "No active weather alerts from OpenWeatherMap or their sources"
    String lastPollTime = new Date().format("HH:mm", tz)
    boolean hasAlert = !(alertActive in ["No active alerts", "N/A", ""])
    String alertBodyHtml
    String alertCss = "<style>.v{container-type:inline-size;width:100%;height:100%;display:flex;flex-direction:column;justify-content:space-around;align-items:center;text-align:center;line-height:1.1}.k,.j{font-weight:bold}.j{text-transform:uppercase}.l{display:-webkit-box;-webkit-box-orient:vertical;-webkit-line-clamp:4;overflow:hidden;font-size:.8em}.i{font-size:.9em;border-top:.05em solid #fff2;padding-top:.5em}@container (min-width:20em){.k{font-size:1.1em}.k,.l{width:94%}.j{font-size:1.8em}.l{font-size:1.2em;-webkit-line-clamp:8}.i{font-size:1.1em}}</style>"

    if (hasAlert) {
        String pre = alertCss + "<div class='v'><div class='k'>⚠️ ${cityName}</div><div class='j' style='color:#ff7777'>${alertActive}</div><div class='l'>"
        String post = "</div><div class='i'>${alertSender != 'N/A' ? '👤 ' + alertSender.take(12) + ' &nbsp;|&nbsp; ' : ''}Updated ${lastPollTime}</div></div>"
        // Budget against the actual badge markup, including the digit count. The
        // badge reports body length only, so its own characters are not included.
        int maxDescLen = Math.min(300, Math.max(0, 1024 - pre.length() - post.length()))
        String desc = alertDescFull.take(maxDescLen)
        if (alertDescFull.length() > desc.length() && desc.length() >= 3) desc = desc.take(desc.length() - 3) + "..."
        alertBodyHtml = pre + desc + post
        if (settings.debugTileEnable == true) {
            while (alertBodyHtml.length() + tileDebugBadge(alertBodyHtml.length()).length() > 1024 && desc.length() > 0) {
                int excess = alertBodyHtml.length() + tileDebugBadge(alertBodyHtml.length()).length() - 1024
                int newLen = Math.max(0, desc.length() - Math.max(1, excess))
                desc = alertDescFull.take(newLen)
                if (alertDescFull.length() > desc.length() && desc.length() >= 3) desc = desc.take(desc.length() - 3) + "..."
                alertBodyHtml = pre + desc + post
            }
        }
    } else {
        alertBodyHtml = alertCss + "<div class='v'><div class='k' style='color:#5f5'>☑️ ${cityName}</div><div class='j' style='color:#5f5'>No Active Alerts</div><div class='l'>No active weather alerts from OpenWeatherMap or their sources</div><div class='i'>Updated ${lastPollTime}</div></div>"
    }

    sendIfChanged(name: "currentAlertTile", value: appendTileDebug(alertBodyHtml))

	// SECTION 4: currentMoonPhaseTile
    Map moonVals = calcMoonPhaseValue(todayData, tomData, tdaData)
    String liveSvg = calcMoonPhaseSvgImage(todayData, tomData, tdaData)

    String moonPhaseText = moonVals.text ?: (device.currentValue("todayMoonPhaseText") ?: "Unknown")
    String moonSvg       = liveSvg ?: (device.currentValue("todayMoonPhaseSvgImage") ?: "")
    String moonPngUrl    = moonVals.png ?: (device.currentValue("todayMoonPhasePngImageUrl") ?: "")

    def moonAltText = device.currentValue("currentMoonAltitudeText") ?: "--°"
    def moonAzText  = device.currentValue("currentMoonAzimuthText") ?: "--°"

    String graphicDisplay = ""
    if (settings.displayTileMoonPhaseSVGEnable == true && moonSvg != "") {
        graphicDisplay = moonSvg
    } else if (moonPngUrl != "") {
        graphicDisplay = "<img src='${moonPngUrl}' style='width:100%;height:100%'>"
    } else {
        String moonEmoji = moonVals.emoji ?: (device.currentValue("todayMoonPhaseEmojiIcon") ?: "🌑")
        graphicDisplay = "<div style='font-size:3em;line-height:1'>${moonEmoji}</div>"
    }

	String moonBodyHtml = "<style>.m{height:100%;container-type:inline-size;display:grid;place-items:center}.g{position:relative;width:90%;aspect-ratio:1}.x{position:absolute;inset:0;display:grid;place-content:center;text-align:center;font-family:sans-serif;font-weight:bold;text-shadow:1px 1px 2px #000,-1px -1px 2px #000}.p{font-size:1.5em}.o{font-size:.9em}@container(min-width:15em){.p{font-size:1.8em}.o{font-size:1.6em}}</style>" +
                          "<div class='m'><div class='g'>" + graphicDisplay + "<div class='x'><div class='p'>${moonPhaseText}</div><div class='o'>Alt:${moonAltText} | Az:${moonAzText}</div></div></div></div>"
    sendIfChanged(name: "currentMoonPhaseTile", value: appendTileDebug(moonBodyHtml))
    long tileDurationMs = now() - tileStartedAt
    if (owmRuntimeMetrics?.active == true) {
        owmRuntimeMetrics.tileGenerationMs = ((owmRuntimeMetrics.tileGenerationMs ?: 0L) as long) + tileDurationMs
        owmRuntimeMetrics.lastTileGenerationMs = tileDurationMs
    }
}

private void pollOWMAPI() {
    logDebug "Building OpenWeatherMap API HTTP Request..."
    def lat = state.usedLatitude
    def lon = state.usedLongitude
    def version = settings.apiSelection ?: "3.0"
    
    if (!apiKey) {
        logError "API request aborted: Missing API Key."
        return
    }
    
    String excludeList = (settings.overrideMinutelyExclude == true) ? "hourly" : "minutely,hourly"
    
    String apiUrl = ""
    switch(version) {
        case "2.5":
            apiUrl = "https://api.openweathermap.org/data/2.5/onecall?lat=${lat}&lon=${lon}&exclude=${excludeList}&appid=${apiKey}"
            break
        case "3.0":
        case "4.0":
            apiUrl = "https://api.openweathermap.org/data/3.0/onecall?lat=${lat}&lon=${lon}&exclude=${excludeList}&appid=${apiKey}"
            break
        default:
            logError "Unknown API Version Selection: ${version}"
            return
    }
    
    def params = [uri: apiUrl, contentType: "application/json", timeout: 15]
    
    if (!settings.aPIKeyExposedEnable) {
        logDebug "Polling OpenWeatherMap via URL: ${apiUrl.replaceAll(/appid=[^&]+/, 'appid=***')}"
    } else {
        logDebug "Polling OpenWeatherMap via URL: ${apiUrl}"
    }

    try {
        httpGet(params) { response ->
            if (response.status == 200 && response.data) {
                state.lastResponseCode = response.status.toString()
                
                long currentUnixEpochSeconds = now() / 1000L
                state.lastUpdatedDateTime = currentUnixEpochSeconds
    
                String chosenFormat = settings.DateTimeForm ?: "1"
                if (chosenFormat == "10") {
                    state.lastUpdatedDateTimeText = "${currentUnixEpochSeconds}"
                } else {
                    Map formattedMap = convertDateTimeFormat(currentUnixEpochSeconds, chosenFormat)
                    state.lastUpdatedDateTimeText = formattedMap.dateTime
                }
                parseOWMData(response.data)
            } else {
                logError "OWM API call failed with status code: ${response.status}"
                state.lastResponseCode = response.status.toString()
            }
        }
    } catch (Exception e) {
        logError "OWM API request failed: ${e.message}"
        if (e.hasProperty("statusCode")) {
            state.lastResponseCode = "${e.statusCode}"
        }
    }
}

private void parseOWMData(Map json) {
    long parseStartedNs = now()
    if (!json) {
        logWarn "parseOWMData received an empty payload map."
        return
    }
    
    logDebug "Parsing newly received OpenWeatherMap response data structure..."
    String calculatedCityAttr = state.usedCity ?: "Local Area"
    String iconBasePath = calcIconBasePath(settings.altIconLoc)
    
    // Digest minutely rainfall/precipitation payload
    calcMinutelyPrecipitation(json.minutely ?: [])

    if (json.lat != null) sendIfChanged(name: "apiLatitude", value: json.lat)
    if (json.lon != null) sendIfChanged(name: "apiLongitude", value: json.lon)
    if (json.timezone != null) sendIfChanged(name: "apiTimezone", value: json.timezone)
    if (json.timezone_offset != null) sendIfChanged(name: "apiTimezoneOffset", value: json.timezone_offset)

    long liveSunrise = 0
    long liveSunset = 0

    def currentData = json.current ?: [:]
    if (currentData) {
        logTrace "Current weather data payload extracted successfully."
        if (currentData.sunrise) {
            liveSunrise = currentData.sunrise.toLong()
            state.todaySunriseEpoch = liveSunrise
        }
        if (currentData.sunset) {
            liveSunset = currentData.sunset.toLong()
            state.todaySunsetEpoch = liveSunset
        }
        
        // Current weather uses '1h' map key
        def cRain = (currentData.rain instanceof Map) ? (currentData.rain?.getAt("1h") ?: 0.0) : (currentData.rain ?: 0.0)
        def cSnow = (currentData.snow instanceof Map) ? (currentData.snow?.getAt("1h") ?: 0.0) : (currentData.snow ?: 0.0)
        currentData["calculatedRain"] = cRain
        currentData["calculatedSnow"] = cSnow
    }
    
    BigDecimal currentSunAlt = calcSunPosition()
    calcMoonPosition()
    calcBetwixtState(currentSunAlt, liveSunrise, liveSunset)
    calcIsDayState(currentSunAlt)
    calcCurrentTwilight()
    
    def dailyList = json.daily ?: []
    def data0 = dailyList.size() > 0 ? dailyList[0] : [:]
    def data1 = dailyList.size() > 1 ? dailyList[1] : [:]
    def data2 = dailyList.size() > 2 ? dailyList[2] : [:]

    // Retain authoritative raw API measurements in state for immediate preference-change recalculation
    state.lastOwmPayload = [
        current: currentData,
        today: data0,
        tom: data1,
        tda: data2
    ]
    
    if (data0 && data0.dt != null) sendIfChanged(name: "todayDate", value: data0.dt)
    if (data1 && data1.dt != null) sendIfChanged(name: "tomDate", value: data1.dt)
    if (data2 && data2.dt != null) sendIfChanged(name: "tdaDate", value: data2.dt)
    
    calcAlertsState(json, calculatedCityAttr, iconBasePath)

    sendOWMData(currentData, data0, data1, data2)
    
    if (liveSunrise > 0 && liveSunset > 0) {
        updateDynamicSchedules(liveSunrise, liveSunset)
    }
	
    calcMoonPhaseValue(data0, data1, data2)
    calcMoonPhaseSvgImage(data0, data1, data2)

    if (state.isInitializing == true) {
        state.isInitializing = false
        logDebug "Driver is initializing. Scheduling secondary out-of-band text refresh to prevent DB race conditions."
        
        def liveClouds = currentData?.clouds != null ? currentData.clouds : null
        
        BigDecimal freshLux = calcCurrentIlluminance(currentSunAlt, liveClouds)
        BigDecimal freshTemp = currentData?.temp != null ? convertKelvin(currentData.temp) : null
        BigDecimal freshPress = currentData?.pressure != null ? convertPressure(currentData.pressure) : null
        BigDecimal freshWind = currentData?.wind_speed != null ? convertWindSpeed(currentData.wind_speed) : null
        BigDecimal freshHum = currentData?.humidity != null ? convertHumidity(currentData.humidity, currentData.temp, currentData.pressure) : null

        runIn(2, "scheduledTextValue", [data: [freshLux, freshTemp, freshPress, freshWind, freshHum, currentData, data0, data1, data2, json]])
    } else {
        generateTiles(currentData, data0, data1, data2)
    }
    if (owmRuntimeMetrics?.active == true) {
        owmRuntimeMetrics.parseMs = (long)(now() - parseStartedNs)
    }
}

private void sendOWMData(Map current, Map today, Map tom, Map tda) {
    logDebug "sendOWMData initiated. Dispatching events to device attributes..."
    logTrace "sendOWMData Current section starting"

    String tempCapUnit = getCapabilityUnit(settings.temperatureUnit ?: "°F")
    String pressCapUnit = getCapabilityUnit(settings.pressureUnit ?: "inHg")
    String humCapUnit = getCapabilityUnit(settings.humidityUnit ?: "%")

    // 1. CURRENT DATA DISPATCHES
    if (current) {
        def rawRain = current.calculatedRain ?: 0.00
        def rawSnow = current.calculatedSnow ?: 0.00
        
        def rainVal = convertPrecipDepth(rawRain)
        def snowVal = convertPrecipDepth(rawSnow)
        
        String preUnit = (settings.precipAccumUnit == "none" || settings.precipAccumUnit == null) ? "" : "${settings.precipAccumUnit}"
        String spaceStr = (preUnit == '"' || preUnit == "") ? "" : " "

        sendIfChanged(name: "currentRainfall", value: rainVal)
        sendIfChanged(name: "currentSnowfall", value: snowVal)
        sendIfChanged(name: "currentRainfallText", value: "${rainVal}${spaceStr}${preUnit}")
        sendIfChanged(name: "currentSnowfallText", value: "${snowVal}${spaceStr}${preUnit}")
        
        if (current.sunrise != null) sendIfChanged(name: "currentSunriseTime", value: current.sunrise)
        if (current.sunset  != null) sendIfChanged(name: "currentSunsetTime",  value: current.sunset)
    
        // Sequence: 1. Temperature, 2. Pressure, 3. Humidity (so g/kg³ mixing ratio has fresh temp & pressure)
        if (current.temp != null) {
            BigDecimal calcTemp = convertKelvin(current.temp)
            sendIfChanged(name: "currentTemperature", value: calcTemp)
            sendIfChanged(name: "temperature", value: calcTemp, unit: tempCapUnit)
        }
        if (current.feels_like != null) sendIfChanged(name: "currentFeelsLike", value: convertKelvin(current.feels_like))
        if (current.dew_point != null) sendIfChanged(name: "currentDewPoint", value: convertKelvin(current.dew_point))
        if (current.pressure != null) {
            BigDecimal calcPressure = convertPressure(current.pressure)
            sendIfChanged(name: "currentPressure", value: calcPressure)
            sendIfChanged(name: "pressure", value: calcPressure, unit: pressCapUnit)
        }
        if (current.humidity != null) {
            BigDecimal calcHumidity = convertHumidity(current.humidity, current.temp, current.pressure)
            sendIfChanged(name: "currentHumidity", value: calcHumidity)
            sendIfChanged(name: "humidity", value: calcHumidity, unit: humCapUnit)
        }
        if (current.uvi != null) {
            sendIfChanged(name: "currentUVI", value: current.uvi)
            sendIfChanged(name: "ultravioletIndex", value: current.uvi)
        }
        if (current.visibility != null) {
            BigDecimal visDist = convertVisibilityDistance(current.visibility)
            String visUnitSuffix = getVisibilitySuffix()
            String visSpace = (visUnitSuffix == "") ? "" : " "
            sendIfChanged(name: "currentVisibility", value: visDist)
            sendIfChanged(name: "currentVisibilityText", value: "${visDist}${visSpace}${visUnitSuffix}")
        }
        if (current.clouds != null) sendIfChanged(name: "currentCloudPCT", value: current.clouds)
               
        if (current.wind_speed != null) sendIfChanged(name: "currentWindSpeed", value: convertWindSpeed(current.wind_speed))
        if (current.wind_deg != null) sendIfChanged(name: "currentWindDeg", value: current.wind_deg)
        if (current.wind_gust != null) sendIfChanged(name: "currentWindGust", value: convertWindSpeed(current.wind_gust))
		if (current.wind_deg != null) {
            Map wDir = convertWindDirectionState(current.wind_deg)
            sendIfChanged(name: "currentWindDirCardinal", value: wDir.cardinal)
            sendIfChanged(name: "currentWindDirFull", value: wDir.full)
            sendIfChanged(name: "currentWindDirImageUrl", value: wDir.iconUrl)
            sendIfChanged(name: "currentWindDirectionImage", value: wDir.icon)
            sendIfChanged(name: "currentWindDirectionEmojiIcon", value: wDir.emoji)
        }
        
        if (current.weather && current.weather[0]) {
            Integer code = current.weather[0].id != null ? current.weather[0].id.toInteger() : 0
            String omiIcon = current.weather[0].icon ?: "01d"

            sendIfChanged(name: "currentConditionCode", value: code)
            sendIfChanged(name: "currentConditionType", value: current.weather[0].main)
            sendIfChanged(name: "currentConditionTypeDesc", value: current.weather[0].description)
            sendIfChanged(name: "currentConditionImageName", value: "${omiIcon}.png")
            
            Map condDetails = lookupConditionDetails(code)
            sendIfChanged(name: "currentConditionTypeAltDesc", value: condDetails.desc)

            String finalIconUrl = constructConditionIconUrl(code, omiIcon, "current")
            sendIfChanged(name: "currentConditionAltImage", value: finalIconUrl)
        }
        logTrace "sendOWMData Current section ended"
    }

    // 2. FORECAST DISPATCHES
    def forecastDays = [
        [prefix: "today", map: today],
        [prefix: "tom",   map: tom],
        [prefix: "tda",   map: tda]
    ]

    forecastDays.each { day ->
        String prefix = day.prefix
        Map data = day.map

        if (data) {
            logTrace "sendOWMData ${prefix} section started"

            if (data.sunrise != null)    sendIfChanged(name: "${prefix}SunriseTime", value: data.sunrise)
            if (data.sunset != null)     sendIfChanged(name: "${prefix}SunsetTime",  value: data.sunset)
            if (data.pop != null)        sendIfChanged(name: "${prefix}POP", value: data.pop)
            if (data.summary != null)    sendIfChanged(name: "${prefix}Summary", value: data.summary)
            if (data.moonrise != null)   sendIfChanged(name: "${prefix}MoonriseTime", value: data.moonrise)
            if (data.moonset != null)    sendIfChanged(name: "${prefix}MoonsetTime", value: data.moonset)
            if (data.moon_phase != null) sendIfChanged(name: "${prefix}MoonPhase", value: data.moon_phase)
            
            // Daily forecast rain/snow are direct doubles, not maps
            def fRain = (data.rain instanceof Number) ? data.rain : 0.0
            def fSnow = (data.snow instanceof Number) ? data.snow : 0.0
            sendIfChanged(name: "${prefix}Rain", value: convertPrecipDepth(fRain))
            sendIfChanged(name: "${prefix}Snow", value: convertPrecipDepth(fSnow))
            
			if (data.weather && data.weather[0]) {
				Integer code = data.weather[0].id != null ? data.weather[0].id.toInteger() : 0
				String omiIcon = data.weather[0].icon ?: "01d"

				sendIfChanged(name: "${prefix}ConditionCode", value: code)
				sendIfChanged(name: "${prefix}ConditionType", value: data.weather[0].main)
				sendIfChanged(name: "${prefix}ConditionTypeDesc", value: data.weather[0].description)
				sendIfChanged(name: "${prefix}ConditionImageName", value: "${omiIcon}.png")

				Map condDetails = lookupConditionDetails(code)
				sendIfChanged(name: "${prefix}ConditionTypeAltDesc", value: condDetails.desc)

				String finalIconUrl = constructConditionIconUrl(code, omiIcon, prefix)
				sendIfChanged(name: "${prefix}ConditionAltImage", value: finalIconUrl)
			}

            if (data.temp) {
                ["min", "max", "day", "night", "eve", "morn"].each { tKey ->
                    if (data.temp[tKey] != null) {
                        sendIfChanged(name: "${prefix}Temp${tKey.capitalize()}", value: convertKelvin(data.temp[tKey]))
                    }
                }
            }

            if (data.feels_like) {
                ["day", "night", "eve", "morn"].each { fKey ->
                    if (data.feels_like[fKey] != null) {
                        sendIfChanged(name: "${prefix}FeelsLike${fKey.capitalize()}", value: convertKelvin(data.feels_like[fKey]))
                    }
                }
            }

            if (data.pressure != null)   sendIfChanged(name: "${prefix}Pressure", value: convertPressure(data.pressure))
            if (data.humidity != null)   sendIfChanged(name: "${prefix}Humidity", value: convertHumidity(data.humidity, data.temp?.day, data.pressure))
            if (data.dew_point != null)  sendIfChanged(name: "${prefix}DewPoint", value: convertKelvin(data.dew_point))
            if (data.uvi != null)        sendIfChanged(name: "${prefix}UVI", value: data.uvi)
            if (data.clouds != null)     sendIfChanged(name: "${prefix}CloudPCT", value: data.clouds)
            if (data.wind_gust != null)  sendIfChanged(name: "${prefix}WindGust", value: convertWindSpeed(data.wind_gust))
            if (data.wind_deg != null)   sendIfChanged(name: "${prefix}WindDeg", value: data.wind_deg)
            if (data.wind_speed != null) sendIfChanged(name: "${prefix}WindSpeed", value: convertWindSpeed(data.wind_speed))

			if (data.wind_deg != null) {
                Map wDir = convertWindDirectionState(data.wind_deg)
                sendIfChanged(name: "${prefix}WindDirCardinal", value: wDir.cardinal)
                sendIfChanged(name: "${prefix}WindDirFull", value: wDir.full)
                sendIfChanged(name: "${prefix}WindDirImageUrl", value: wDir.iconUrl)
                sendIfChanged(name: "${prefix}WindDirectionImage", value: wDir.icon)
                sendIfChanged(name: "${prefix}WindDirectionEmojiIcon", value: wDir.emoji)
            }
            logTrace "sendOWMData ${prefix} section ended"
        }
    }

    // 3. ILLUMINANCE & OUT-OF-BAND MATH EXECUTION
    BigDecimal currentSunAlt = state.currentSunAltitude != null ? state.currentSunAltitude.toBigDecimal() : (device.currentValue("currentSunAltitude")?.toBigDecimal() ?: 0.0)
    
    def liveClouds = current?.clouds != null ? current.clouds : null
    BigDecimal freshLux = calcCurrentIlluminance(currentSunAlt, liveClouds)
    
    BigDecimal freshTemp = current?.temp != null ? convertKelvin(current.temp) : null
    BigDecimal freshPress = current?.pressure != null ? convertPressure(current.pressure) : null
    BigDecimal freshWind = current?.wind_speed != null ? convertWindSpeed(current.wind_speed) : null
    BigDecimal freshHum = current?.humidity != null ? convertHumidity(current.humidity, current.temp, current.pressure) : null

    calcTextValue(freshLux, freshTemp, freshPress, freshWind, freshHum, current, today, tom, tda)
    calcMoonPhaseValue(today, tom, tda)
    calcMoonPhaseSvgImage(today, tom, tda)
    
    logDebug "sendOWMData event parsing complete."
}

// -----------------CONVERTERS & PATH CENTRALIZATION

/**
 * Single, authoritative helper establishing whether alternate icon resolution should be active.
 * Alternate icons are only considered active if altIconsEnable is true AND altIconLoc is non-blank.
 */
private boolean isAltIconsActive() {
    return (settings.altIconsEnable == true && settings.altIconLoc != null && settings.altIconLoc.trim() != "")
}

/**
 * Normalizes directory-style base URLs safely.
 * Handles standard directories, query string parameters (?), and URL fragments (#).
 * Supported formats:
 * - Standard directory URLs: http(s)://domain.com/path/ -> returns http(s)://domain.com/path/
 * - Base URLs without trailing slash: http(s)://domain.com/path -> appends '/'
 * - URLs with query string or fragment: http(s)://domain.com/path?key=val -> preserves structure
 */
private String normalizeBaseDirectoryUrl(String rawUrl, String defaultFallback) {
    String base = (rawUrl != null && rawUrl.trim() != "") ? rawUrl.trim() : defaultFallback
    if (!base) return ""
    
    // Check if URL contains query strings (?) or fragments (#)
    int queryOrFragIdx = base.indexOf('?')
    if (queryOrFragIdx == -1) queryOrFragIdx = base.indexOf('#')
    
    if (queryOrFragIdx != -1) {
        String mainPath = base.substring(0, queryOrFragIdx)
        String queryOrFrag = base.substring(queryOrFragIdx)
        if (!mainPath.endsWith("/")) mainPath += "/"
        return mainPath + queryOrFrag
    } else {
        if (!base.endsWith("/")) base += "/"
        return base
    }
}

/**
 * Appends a filename cleanly to a normalized base URL, correctly inserting the filename
 * prior to any existing query string (?) or URL fragment (#).
 */
private String appendFilenameToUrl(String baseUrl, String filename) {
    if (!baseUrl || baseUrl.trim() == "") return ""
    if (!filename) return baseUrl
    
    int queryOrFragIdx = baseUrl.indexOf('?')
    if (queryOrFragIdx == -1) queryOrFragIdx = baseUrl.indexOf('#')
    
    if (queryOrFragIdx != -1) {
        String mainPath = baseUrl.substring(0, queryOrFragIdx)
        String queryOrFrag = baseUrl.substring(queryOrFragIdx)
        if (!mainPath.endsWith("/")) mainPath += "/"
        return mainPath + filename + queryOrFrag
    } else {
        String normBase = baseUrl.endsWith("/") ? baseUrl : baseUrl + "/"
        return normBase + filename
    }
}

/**
 * Centralized Weather Condition Icon URL Construction Routine
 * Enforces unified day/night logic and icon path resolution across attributes and tile renderers.
 * Note: Forecast periods (today, tom, tda) are explicitly forced to daytime icons (isDay = true).
 */
private String constructConditionIconUrl(Integer code, String omiIcon, String periodPrefix = "current") {
    String basePath = state.iconBasePath ?: calcIconBasePath(settings.altIconLoc)
    
    if (isAltIconsActive()) {
        Map condDetails = lookupConditionDetails(code)
        boolean isDay = true
        
        if (periodPrefix == "current") {
            BigDecimal currentSunAlt = state.currentSunAltitude != null ? state.currentSunAltitude.toBigDecimal() : (device.currentValue("currentSunAltitude")?.toBigDecimal() ?: 0.0)
            isDay = (currentSunAlt >= -0.833)
        } else {
            // Forecast columns (today, tom, tda) always display daytime icons regardless of hub local time
            isDay = true
        }
        
        String iconFilename = isDay ? condDetails.altDay : condDetails.altNight
        return appendFilenameToUrl(basePath, iconFilename)
    } else {
        String iconFile = omiIcon ? "${omiIcon}.png" : "01d.png"
        // Ensure standard OWM icons for forecast columns also default to daytime variants when specified
        if (periodPrefix != "current" && iconFile.endsWith("n.png")) {
            iconFile = iconFile.replace("n.png", "d.png")
        }
        return appendFilenameToUrl(basePath, iconFile)
    }
}

/**
 * Refreshes all stored image URL attributes, formatted text attributes, and dashboard tiles
 * immediately on preference changes without issuing external OWM API requests.
 */
private void refreshImageUrlsAndTiles() {
    logDebug "Refreshing stored image URL attributes, text attributes, and dashboard tiles after preference update..."
    
    // 1. Refresh Current Condition Image URL
    Integer cCode = device.currentValue("currentConditionCode")?.toInteger() ?: 800
    String cOmi = device.currentValue("currentConditionImageName")?.toString()?.replace(".png", "") ?: "01d"
    sendIfChanged(name: "currentConditionAltImage", value: constructConditionIconUrl(cCode, cOmi, "current"))

    // 2. Refresh Daily Forecast Condition Image URLs
    ["today", "tom", "tda"].each { prefix ->
        Integer fCode = device.currentValue("${prefix}ConditionCode")?.toInteger() ?: 800
        String fOmi = device.currentValue("${prefix}ConditionImageName")?.toString()?.replace(".png", "") ?: "01d"
        sendIfChanged(name: "${prefix}ConditionAltImage", value: constructConditionIconUrl(fCode, fOmi, prefix))
    }

    // 3. Refresh Wind Direction Image URLs across ALL 4 periods (current, today, tom, tda)
    ["current", "today", "tom", "tda"].each { prefix ->
        def windDegVal = device.currentValue("${prefix}WindDeg")
        String targetAttrPrefix = (prefix == "current") ? "current" : prefix
        String imageAttr = (prefix == "current") ? "currentWindDirectionImage" : "${prefix}WindDirectionImage"
        
        if (windDegVal != null) {
            Map wDir = convertWindDirectionState(windDegVal)
            sendIfChanged(name: "${targetAttrPrefix}WindDirImageUrl", value: wDir.iconUrl)
            sendIfChanged(name: imageAttr, value: wDir.icon)
        } else {
            // Guarantee stale URLs are cleared if no wind direction data is stored
            sendIfChanged(name: "${targetAttrPrefix}WindDirImageUrl", value: "")
            sendIfChanged(name: imageAttr, value: "💨")
        }
    }

    // 4. Refresh Formatted Text Attributes, Moon Phase Image URLs & Tiles using retained raw payload if present
    Map savedPayload = (state.lastOwmPayload instanceof Map) ? state.lastOwmPayload : [:]
    Map curMap = savedPayload.current ?: [:]
    Map todMap = savedPayload.today ?: [:]
    Map tomMap = savedPayload.tom ?: [:]
    Map tdaMap = savedPayload.tda ?: [:]

    calcTextValue(null, null, null, null, null, curMap, todMap, tomMap, tdaMap)
    calcMoonPhaseValue(todMap, tomMap, tdaMap)
    calcMoonPhaseSvgImage(todMap, tomMap, tdaMap)
    generateTiles(curMap, todMap, tomMap, tdaMap)
}

private Map convertDateTimeFormat(def epochSeconds, String formatOption) {
    if (epochSeconds == null) {
        logDebug "convertDateTimeFormat received a null epoch timestamp value."
        return [dateTime: "--", date: "--", time: "--"]
    }
    
    long msecs = epochSeconds.toLong() * 1000L
    Date dateObject = new Date(msecs)
    
    TimeZone tz = location?.timeZone ?: TimeZone.getDefault()
    if (device.currentValue("apiTimezone") != null) {
        tz = TimeZone.getTimeZone(device.currentValue("apiTimezone").toString())
    }
    
    String DTFormat = ""
    String dateFormat = ""
    String timeFormat = ""
    
    switch(formatOption?.toString()) {
        case '1': DTFormat = 'M/d/yyyy h:mm a';  dateFormat = 'M/d/yyyy';   timeFormat = 'h:mm a'; break
        case '2': DTFormat = 'M/d/yyyy HH:mm';   dateFormat = 'M/d/yyyy';   timeFormat = 'HH:mm'; break
        case '3': DTFormat = 'MM/dd/yyyy h:mm a'; dateFormat = 'MM/dd/yyyy'; timeFormat = 'h:mm a'; break
        case '4': DTFormat = 'MM/dd/yyyy HH:mm';  dateFormat = 'MM/dd/yyyy'; timeFormat = 'HH:mm'; break
        case '5': DTFormat = 'd/M/yyyy h:mm a';  dateFormat = 'd/M/yyyy';   timeFormat = 'h:mm a'; break
        case '6': DTFormat = 'd/M/yyyy HH:mm';   dateFormat = 'd/M/yyyy';   timeFormat = 'HH:mm'; break
        case '7': DTFormat = 'dd/MM/yyyy h:mm a'; dateFormat = 'dd/MM/yyyy'; timeFormat = 'h:mm a'; break
        case '8': DTFormat = 'dd/MM/yyyy HH:mm';  dateFormat = 'dd/MM/yyyy'; timeFormat = 'HH:mm'; break
        case '9': DTFormat = 'yyyy/MM/dd HH:mm';  dateFormat = 'yyyy/MM/dd'; timeFormat = 'HH:mm'; break
        default:  DTFormat = 'M/d/yyyy h:mm a';  dateFormat = 'M/d/yyyy';   timeFormat = 'h:mm a'; break
    }
    
    try {
        return [
            dateTime: dateObject.format(DTFormat, tz),
            date: dateObject.format(dateFormat, tz),
            time: dateObject.format(timeFormat, tz)
        ]
    } catch (Exception e) {
        logError "Exception occurred during convertDateTimeFormat conversion execution: ${e.message}"
        return [dateTime: "--", date: "--", time: "--"]
    }
}

private BigDecimal convertVisibilityDistance(def rawVisibility) {
    BigDecimal meters = rawVisibility?.toBigDecimal()
    if (meters == null) return 0.0
    
    BigDecimal converted = meters
    String targetUnit = settings.visibilityUnit ?: "miles"
    int precision = 1
    
    switch (targetUnit) {
        case "km":
            converted = meters / 1000.0
            precision = 1
            break
        case "miles":
            converted = meters / 1609.344
            precision = 2
            break
        case "ft":
            converted = meters * 3.28084
            precision = 0
            break
        default:
            precision = 0
            break
    }
    return converted.setScale(precision, java.math.RoundingMode.HALF_UP)
}

private BigDecimal convertIlluminance(BigDecimal rawLux) {
    if (rawLux == null) return 0.0
    
    String targetUnit = settings.illuminanceUnit ?: "lx"
    BigDecimal convertedValue = rawLux
    int precision = 0
    
    switch (targetUnit) {
        case "fc":
            convertedValue = rawLux * 0.092903
            precision = 1
            break
        case "ph":
            convertedValue = rawLux * 0.0001
            precision = 4
            break
        case "lx":
        case "none":
        default:
            convertedValue = rawLux
            precision = 0
            break
    }
    
    BigDecimal finalValue = convertedValue.setScale(precision, java.math.RoundingMode.HALF_UP)
    return finalValue < 0 ? 0.0 : finalValue
}

/**
 * Converts raw relative humidity (%) into the selected humidityUnit.
 * Accepts optional raw API temperature (Kelvin) and raw API pressure (hPa) from the current poll;
 * falls back to stored device attributes (converted from user units back to °C and hPa) if omitted.
 */
private BigDecimal convertHumidity(BigDecimal rawHumidity, def rawTempKelvin = null, def rawPressureHpa = null) {
    if (rawHumidity == null || rawHumidity == "") {
        int precision = settings.precisionHumid != null ? settings.precisionHumid.toInteger() : 0
        return new BigDecimal("0.0").setScale(precision, java.math.RoundingMode.HALF_UP)
    }

    String hUnit = settings.humidityUnit ?: "%"
    Double calculatedValue = rawHumidity.toDouble()

    if (hUnit in ["g/m³", "g/kg³"]) {
        // Resolve temperature in Celsius
        Double tempC = null
        if (rawTempKelvin != null && rawTempKelvin.toString().isNumber()) {
            tempC = rawTempKelvin.toDouble() - 273.15
        } else {
            def tempVal = device.currentValue("currentTemperature")
            if (tempVal != null && tempVal.toString().isNumber()) {
                Double storedTemp = tempVal.toDouble()
                String tUnit = settings.temperatureUnit ?: "°F"
                if (tUnit == "°F") {
                    tempC = (storedTemp - 32.0) * 5.0 / 9.0
                } else if (tUnit == "K" || tUnit == "none") {
                    tempC = storedTemp - 273.15
                } else {
                    tempC = storedTemp
                }
            }
        }

        if (tempC != null) {
            Double es = 6.112 * Math.exp((17.67 * tempC) / (tempC + 243.5))
            Double e = (calculatedValue / 100.0) * es

            if (hUnit == "g/m³") {
                calculatedValue = (e * 216.7) / (tempC + 273.5)
            } else if (hUnit == "g/kg³") {
                // Resolve atmospheric pressure in hPa
                Double pressureHpa = null
                if (rawPressureHpa != null && rawPressureHpa.toString().isNumber()) {
                    pressureHpa = rawPressureHpa.toDouble()
                } else {
                    def pressVal = device.currentValue("currentPressure")
                    if (pressVal != null && pressVal.toString().isNumber() && pressVal.toDouble() > 0.0) {
                        Double storedPress = pressVal.toDouble()
                        String pUnit = settings.pressureUnit ?: "inHg"
                        switch (pUnit) {
                            case "inHg": pressureHpa = storedPress * 33.8639; break
                            case "kPa":  pressureHpa = storedPress * 10.0; break
                            case "mmHg": pressureHpa = storedPress * 1.33322; break
                            case "hPa":
                            case "mb":
                            case "none":
                            default:     pressureHpa = storedPress; break
                        }
                    } else {
                        pressureHpa = 1013.25
                    }
                }

                Double denominator = pressureHpa - e
                if (denominator > 0.0) {
                    calculatedValue = 621.99 * e / denominator
                } else {
                    calculatedValue = 0.0
                }
            }
        }
    }

    int precision = (settings.precisionHumid ?: "0").toInteger()
    return BigDecimal.valueOf(calculatedValue).setScale(precision, java.math.RoundingMode.HALF_UP)
}

private BigDecimal convertKelvin(def kelvinVal) {
    BigDecimal K = kelvinVal?.toBigDecimal()
    if (K == null) return 0.0
    BigDecimal converted = K
    
    String targetUnit = settings.temperatureUnit ?: "°F"

    switch (targetUnit) {
        case "°F":
            converted = (K - 273.15) * 1.8 + 32
            break
        case "°C":
            converted = K - 273.15
            break
        case "K":
        case "none":
        default:
            break
    }
    
    int precision = (settings.precisionTemp ?: "2").toInteger()
    return converted.setScale(precision, java.math.RoundingMode.HALF_UP)
}

private BigDecimal convertPrecip(precipVal) {
    int precision = (settings.precisionPrecip != null && settings.precisionPrecip != "") ? settings.precisionPrecip.toInteger() : 2
    
    if (precipVal == null || precipVal == "" || precipVal.toString() == "0") {
        return BigDecimal.ZERO.setScale(precision, java.math.RoundingMode.HALF_UP)
    }
    
    BigDecimal precip = (precipVal instanceof BigDecimal) ? precipVal : new BigDecimal(precipVal.toString())
    
    String unit = settings.precipUnit ?: "inHr"
    if (unit == "inHr") {
        precip = precip * 0.0393701
    }
    
    return precip.setScale(precision, java.math.RoundingMode.HALF_UP)
}

private BigDecimal convertPrecipDepth(precipVal) {
    int precision = (settings.precisionPrecip != null && settings.precisionPrecip != "") ? settings.precisionPrecip.toInteger() : 2
    
    if (precipVal == null || precipVal == "" || precipVal.toString() == "0") {
        return BigDecimal.ZERO.setScale(precision, java.math.RoundingMode.HALF_UP)
    }
    
    BigDecimal precip = (precipVal instanceof BigDecimal) ? precipVal : new BigDecimal(precipVal.toString())
    
    String unit = settings.precipAccumUnit ?: "\""
    if (unit in ["in", "\""]) {
        precip = precip * 0.0393701
    }
    
    return precip.setScale(precision, java.math.RoundingMode.HALF_UP)
}

private BigDecimal convertPressure(def hpaVal) {
    BigDecimal hpa = hpaVal?.toBigDecimal()
    if (hpa == null) return 0.0
    BigDecimal converted = hpa
    
    String targetUnit = settings.pressureUnit ?: "inHg"
    
    switch (targetUnit) {
        case "inHg":
            converted = hpa * 0.029530
            break
        case "mmHg":
            converted = hpa * 0.750062
            break
        case "kPa":
            converted = hpa * 0.1
            break
        case "hPa":
        case "mb":
        case "none":
        default:
            break
    }
    
    int precision = (settings.precisionPress ?: "2").toInteger()
    return converted.setScale(precision, java.math.RoundingMode.HALF_UP)
}

private BigDecimal convertWindSpeed(def msVal) {
    BigDecimal ms = msVal?.toBigDecimal()
    if (ms == null) return 0.0
    BigDecimal converted = ms
    
    String targetUnit = settings.windSpeedUnit ?: "mph"
    
    switch (targetUnit) {
        case "mph":
            converted = ms * 2.23694
            break
        case "kmh":
            converted = ms * 3.6
            break
        case "kt":
            converted = ms * 1.94384
            break
        case "ms":
        case "none":
        default:
            break
    }
    
    int precision = (settings.precisionWind ?: "2").toInteger()
    return converted.setScale(precision, java.math.RoundingMode.HALF_UP)
}

/**
 * Converts a stored display wind speed value back to meters per second (m/s)
 * based on the current windSpeedUnit preference, for accurate Beaufort classification.
 */
private Double convertWindToMs(def displayVal, String unitPref = null) {
    if (displayVal == null || !displayVal.toString().isNumber()) return 0.0d
    double val = displayVal.toDouble()
    String unit = unitPref ?: (settings.windSpeedUnit ?: "mph")
    switch (unit) {
        case "mph":  return val / 2.23694d
        case "kmh":  return val / 3.6d
        case "kt":   return val / 1.94384d
        case "ms":
        case "none":
        default:     return val
    }
}

private Map convertWindDirectionState(degrees) {
    if (degrees == null) {
        logDebug "convertWindDirectionState received null value."
        return [cardinal: "Unknown", full: "Unknown", iconUrl: "", icon: "💨", emoji: "💨"]
    }
    double deg = 0.0
    try {
        deg = degrees.toDouble()
    } catch (Exception e) {
        logError "Failed to parse wind degrees (${degrees}): ${e.message}"
        return [cardinal: "Unknown", full: "Unknown", iconUrl: "", icon: "💨", emoji: "💨"]
    }

    deg = (deg % 360 + 360) % 360
    def cardinals = ["N", "NNE", "NE", "ENE", "E", "ESE", "SE", "SSE", "S", "SSW", "SW", "WSW", "W", "WNW", "NW", "NNW"]
    def fullWords = ["North", "North-Northeast", "Northeast", "East-Northeast", "East", "East-Southeast", "Southeast", "South-Southeast", "South", "South-Southwest", "Southwest", "West-Southwest", "West", "West-Northwest", "Northwest", "North-Northwest"]
    def directionEmojis = ["⬇️", "↙️", "↙️", "↙️", "⬅️", "↖️", "↖️", "↖️", "⬆️", "↗️", "↗️", "↗️", "➡️", "↘️", "↘️", "↘️"]

    int index = (int) Math.round(deg / 22.5) % 16
    String token = cardinals[index]
    String word  = fullWords[index]
    String chosenEmoji = directionEmojis[index]
    
    String finalIconUrl = ""
    String finalIconDisplay = chosenEmoji

    // Wind direction image path resolution (requires explicitly configured altWindDirectionImageLoc)
    String basePath = state.windDirectionImagePath ?: calcWinDirImagePath(settings.altWindDirectionImageLoc)

    if (basePath != null && basePath.trim() != "") {
        String filename = "wind-${token.toLowerCase()}.png"
        finalIconUrl = appendFilenameToUrl(basePath, filename)
        finalIconDisplay = "<img src='${finalIconUrl}' style='height:1em;vertical-align:middle;'>"
    }
    
    return [
        cardinal: token, 
        full: word, 
        iconUrl: finalIconUrl, 
        icon: finalIconDisplay, 
        emoji: chosenEmoji
    ]
}

// ----------------------- CALCS

private void calcMinutelyPrecipitation(List minutelyList) {
    String rateUnit = (settings.precipUnit == "none" || settings.precipUnit == null) ? "" : settings.precipUnit
    String accumUnit = (settings.precipAccumUnit == "none" || settings.precipAccumUnit == null) ? "" : settings.precipAccumUnit
    
    String rateSpace = (rateUnit == '"' || rateUnit == "") ? "" : " "
    String accumSpace = (accumUnit == '"' || accumUnit == "") ? "" : " "

    if (!minutelyList || minutelyList.isEmpty()) {
        logDebug "calcMinutelyPrecipitation: No short-term precipitation data available in payload."
        sendIfChanged(name: "precipNextHrCurrentRate", value: 0.0)
        sendIfChanged(name: "precipNextHrCurrentRateText", value: "0.0${rateSpace}${rateUnit}")
        sendIfChanged(name: "precipNextHrPeakRate", value: 0.0)
        sendIfChanged(name: "precipNextHrPeakRateText", value: "0.0${rateSpace}${rateUnit}")
        sendIfChanged(name: "precipNextHrAccumulation", value: 0.0)
        sendIfChanged(name: "precipNextHrAccumulationText", value: "0.0${accumSpace}${accumUnit}")
        sendIfChanged(name: "precipNextHrStartMinutes", value: -1)
        sendIfChanged(name: "precipNextHrStopMinutes", value: -1)
        sendIfChanged(name: "precipNextHrSummaryText", value: "Short-term precipitation data not provided by API.")
        return
    }

    logDebug "calcMinutelyPrecipitation: Digesting ${minutelyList.size()} minutely data entries..."

    BigDecimal currentMinuteRate = 0.0
    BigDecimal totalAccumulationMm = 0.0
    BigDecimal peakRateMm = 0.0
    
    int precipStartMinute = -1
    int precipStopMinute = -1
    boolean isPrecipitating = false

    minutelyList.eachWithIndex { entry, idx ->
        if (idx >= 60) return

        BigDecimal precipRate = (entry?.precipitation != null) ? entry.precipitation.toBigDecimal() : 0.0
        
        if (idx == 0) {
            currentMinuteRate = precipRate
        }

        totalAccumulationMm += (precipRate / 60.0)

        if (precipRate > peakRateMm) {
            peakRateMm = precipRate
        }

        if (precipRate > 0) {
            if (precipStartMinute == -1) precipStartMinute = idx
            isPrecipitating = true
        } else if (isPrecipitating && precipStopMinute == -1) {
            precipStopMinute = idx
            isPrecipitating = false
        }
    }

    BigDecimal displayCurrentRate = convertPrecip(currentMinuteRate)
    BigDecimal displayTotalAccum = convertPrecipDepth(totalAccumulationMm)
    BigDecimal displayPeakRate = convertPrecip(peakRateMm)

    boolean currentlyPrecipitating = (currentMinuteRate > 0)
    int minutesUntilPrecipStart = currentlyPrecipitating ? 0 : precipStartMinute
    
    // Default stop minutes cap at 60 when rain continues past window
    int minutesUntilPrecipStop = precipStopMinute
    if (precipStopMinute == -1 && precipStartMinute != -1) {
        minutesUntilPrecipStop = 60
    }

    String summaryText = ""
    if (precipStartMinute == -1) {
        summaryText = "No precipitation expected in the next hour."
    } else if (currentlyPrecipitating) {
        if (precipStopMinute != -1) {
            summaryText = "Precipitation active now, stopping in ${precipStopMinute} min (peak ${displayPeakRate}${rateSpace}${rateUnit})."
        } else {
            summaryText = "Precipitation active now and continuing through the next hour (peak ${displayPeakRate}${rateSpace}${rateUnit})."
        }
    } else {
        if (precipStopMinute != -1) {
            summaryText = "Precipitation starting in ${precipStartMinute} min and stopping in ${precipStopMinute} min (peak ${displayPeakRate}${rateSpace}${rateUnit})."
        } else {
            summaryText = "Precipitation starting in ${precipStartMinute} min and continuing through the next hour (peak ${displayPeakRate}${rateSpace}${rateUnit})."
        }
    }

    String currentRateText = "${displayCurrentRate}${rateSpace}${rateUnit}"
    String peakRateText = "${displayPeakRate}${rateSpace}${rateUnit}"
    String accumulationText = "${displayTotalAccum}${accumSpace}${accumUnit}"

    sendIfChanged(name: "precipNextHrCurrentRate", value: displayCurrentRate)
    sendIfChanged(name: "precipNextHrCurrentRateText", value: currentRateText)
    sendIfChanged(name: "precipNextHrPeakRate", value: displayPeakRate)
    sendIfChanged(name: "precipNextHrPeakRateText", value: peakRateText)
    sendIfChanged(name: "precipNextHrAccumulation", value: displayTotalAccum)
    sendIfChanged(name: "precipNextHrAccumulationText", value: accumulationText)
    sendIfChanged(name: "precipNextHrStartMinutes", value: minutesUntilPrecipStart)
    sendIfChanged(name: "precipNextHrStopMinutes", value: minutesUntilPrecipStop)
    sendIfChanged(name: "precipNextHrSummaryText", value: summaryText)

    logDebug "precipNextHr Short-Term Precip Parsed -> Start in: ${minutesUntilPrecipStart} min | Stop in: ${minutesUntilPrecipStop} min | Current Rate: ${currentRateText} | Peak Rate: ${peakRateText} | 1-Hour Accumulation: ${accumulationText} | ${summaryText}"
}

private String calcIconBasePath(String altIconLoc) {
    if (isAltIconsActive()) {
        String base = normalizeBaseDirectoryUrl(altIconLoc, "")
        logDebug "Calculated Icon Base Path resolved to custom alternate: ${base}"
        return base
    } else {
        String base = "https://openweathermap.org/img/wn/"
        logDebug "Calculated Icon Base Path resolved to default OWM: ${base}"
        return base
    }
}

private String calcMoonPhaseImagePath(String altMPLoc) {
    String defaultPath = "https://raw.githubusercontent.com/thebearmay/hubitat/main/moonPhaseRes/"
    String base = normalizeBaseDirectoryUrl(altMPLoc, defaultPath)
    logDebug "Calculated Moon Phase Image base path resolved to: ${base}"
    return base
}

private String calcWinDirImagePath(String altWDLoc) {
    if (!altWDLoc || altWDLoc.trim() == "") {
        logDebug "Calculated Wind Direction Image base path resolved to empty (no custom path configured)."
        return ""
    }
    String base = normalizeBaseDirectoryUrl(altWDLoc, "")
    logDebug "Calculated Wind Direction Image base path resolved to: '${base}'"
    return base
}

Map calcMoonPhaseValue(Map todayData = [:], Map tomData = [:], Map tdaData = [:]) {
    logDebug "Calculating moon phase icons, text names, and emojis from API payload maps..."
    
    List<String> emojis = ["🌑", "🌒", "🌓", "🌔", "🌕", "🌖", "🌗", "🌘"]
    
    def phases = [
        [sourceMap: todayData, apiKey: "moon_phase", valAttr: "todayMoonPhase", pngAttr: "todayMoonPhasePngImageUrl", textAttr: "todayMoonPhaseText", emojiAttr: "todayMoonPhaseEmojiIcon"],
        [sourceMap: tomData,   apiKey: "moon_phase", valAttr: "tomMoonPhase",   pngAttr: "tomMoonPhasePngImageUrl",   textAttr: "tomMoonPhaseText",   emojiAttr: "tomMoonPhaseEmojiIcon"],
        [sourceMap: tdaData,   apiKey: "moon_phase", valAttr: "tdaMoonPhase",   pngAttr: "tdaMoonPhasePngImageUrl",   textAttr: "tdaMoonPhaseText",   emojiAttr: "tdaMoonPhaseEmojiIcon"]
    ]
    
    boolean isPathOverridden = (settings.altMoonPhaseImagePath != null && settings.altMoonPhaseImagePath.trim() != "")
    Map resultMap = [:]

    phases.each { phase ->
        def rawVal = (phase.sourceMap && phase.sourceMap[phase.apiKey] != null) ? phase.sourceMap[phase.apiKey] : device.currentValue(phase.valAttr)
        
        if (rawVal != null && rawVal.toString().isNumber()) {
            double val = (rawVal.toDouble() % 1.0 + 1.0) % 1.0

            int index = (int) Math.floor((val * 8) + 0.5) % 8
            // Filename conventions: default repository uses 'moon-phase-icon-X.png', custom repository uses 'mpX.png'
            String filename = isPathOverridden ? "mp${index}.png" : "moon-phase-icon-${index}.png"
            
            String basePath = state.moonPhaseImagePath ?: calcMoonPhaseImagePath(settings.altMoonPhaseImagePath)
            String fullPath = appendFilenameToUrl(basePath, filename)
            
            sendIfChanged(name: phase.pngAttr, value: fullPath)

            int emojiIndex = (int) Math.floor((val * 8) + 0.5) % 8
            String chosenEmoji = emojis[emojiIndex]
            sendIfChanged(name: phase.emojiAttr, value: chosenEmoji)

            String phaseName = "Unknown"
            double tolerance = 0.02
            if (val <= tolerance || val >= (1.0 - tolerance)) phaseName = "New Moon"
            else if (val > tolerance && val < (0.25 - tolerance)) phaseName = "Waxing Crescent"
            else if (val >= (0.25 - tolerance) && val <= (0.25 + tolerance)) phaseName = "First Quarter"
            else if (val > (0.25 + tolerance) && val < (0.5 - tolerance)) phaseName = "Waxing Gibbous"
            else if (val >= (0.5 - tolerance) && val <= (0.5 + tolerance)) phaseName = "Full Moon"
            else if (val > (0.5 + tolerance) && val < (0.75 - tolerance)) phaseName = "Waning Gibbous"
            else if (val >= (0.75 - tolerance) && val <= (0.75 + tolerance)) phaseName = "Last Quarter"
            else if (val > (0.75 + tolerance) && val < (1.0 - tolerance)) phaseName = "Waning Crescent"
            
            sendIfChanged(name: phase.textAttr, value: phaseName)

            if (phase.valAttr == "todayMoonPhase") {
                resultMap.text = phaseName
                resultMap.png = fullPath
                resultMap.emoji = chosenEmoji
            }
        }
    }
    return resultMap
}

String calcMoonPhaseSvgMask(double phase, String path) {
    double rx1 = 127.0, rx2 = 127.0
    int sf1 = 1, sf2 = 1
    if (phase <= 0.25) { rx1 *= (1 - 4 * phase) }
    else if (phase <= 0.50) { rx1 *= (4 * phase - 1); sf1 = 0 }
    else if (phase <= 0.75) { rx2 *= (3 - 4 * phase); sf2 = 0 }
    else { rx2 *= (4 * phase - 3) }

    String surfaceUrl = appendFilenameToUrl(path, 'lunar_surface.png')

    return """<svg viewBox="0 0 256 256"><filter id="b"><feGaussianBlur stdDeviation="6"/></filter><mask id="a"><path d="M128 1A${rx1.round(1)} 127 180 0 $sf1 128 255A${rx2.round(1)} 127 180 0 $sf2 128 1z" fill="#fff" filter="url(#b)"/></mask><image href="${surfaceUrl}"/><circle cx="128" cy="128" r="127" mask="url(#a)" fill="#000c"/></svg>"""
}

String calcMoonPhaseSvgImage(Map todayData = [:], Map tomData = [:], Map tdaData = [:]) {
    logDebug "Evaluating moon phase calculations for SVG output variables..."
    
    String path = state.moonPhaseImagePath ?: calcMoonPhaseImagePath(settings.altMoonPhaseImagePath)
    String todaySvg = ""

    def targets = [
        [sourceMap: todayData, apiKey: "moon_phase", valAttr: "todayMoonPhase", targetAttr: "todayMoonPhaseSvgImage"],
        [sourceMap: tomData,   apiKey: "moon_phase", valAttr: "tomMoonPhase",   targetAttr: "tomMoonPhaseSvgImage"],
        [sourceMap: tdaData,   apiKey: "moon_phase", valAttr: "tdaMoonPhase",   targetAttr: "tdaMoonPhaseSvgImage"]
    ]
    
    targets.each { entry ->
        def rawVal = (entry.sourceMap && entry.sourceMap[entry.apiKey] != null) ? entry.sourceMap[entry.apiKey] : device.currentValue(entry.valAttr)
        if (rawVal != null && rawVal.toString().isNumber()) {
            double val = (rawVal.toDouble() % 1.0 + 1.0) % 1.0
            String svgContent = calcMoonPhaseSvgMask(val, path)
            sendIfChanged(name: entry.targetAttr, value: svgContent)

            if (entry.targetAttr == "todayMoonPhaseSvgImage") {
                todaySvg = svgContent
            }
        }
    }
    return todaySvg
}

private void calcAlertsState(Map json, String calculatedCityAttr, String iconBasePath) {
    def alerts = json?.alerts ?: []
    String alertActive = "No active alerts"
    String currentAlertSender = "N/A"
    String currentAlertDesc = "No active alerts"
    TimeZone tz = location?.timeZone ?: TimeZone.getDefault()
    String lastPollTime = new Date().format("HH:mm", tz)
    String currentAlertDescFull = "No active alerts for ${calculatedCityAttr} at last poll as of ${lastPollTime}"

    if (alerts.size() > 0) {
        def a = alerts[0]
        alertActive = a.event ?: "Active Alert"
        currentAlertSender = a.sender_name ?: "Unknown"
		currentAlertDesc = a.description ? (a.description.length() > 100 ? a.description.take(100) + "..." : a.description) : "Alert details unavailable"
        currentAlertDescFull = (a.description ?: "N/A") + " as of ${lastPollTime}"
    }

    sendIfChanged(name: "currentAlert", value: alertActive)
    sendIfChanged(name: "currentAlertSender", value: currentAlertSender)
    sendIfChanged(name: "currentAlertDesc", value: currentAlertDesc)
    sendIfChanged(name: "currentAlertDescFull", value: currentAlertDescFull)
}

private BigDecimal calcSunPosition() {
    int precision = (settings.precisionSunMoonAngles ?: "0").toInteger()
    BigDecimal locLat = state.usedLatitude != null ? state.usedLatitude.toBigDecimal() : location?.latitude
    BigDecimal locLon = state.usedLongitude != null ? state.usedLongitude.toBigDecimal() : location?.longitude

    if (locLat == null || locLon == null) {
        logWarn "calcSunPosition: Latitude or Longitude coordinates are unavailable."
        return 0.0
    }

    Calendar cal = Calendar.getInstance(TimeZone.getTimeZone("UTC"))
    double hour = cal.get(Calendar.HOUR_OF_DAY) + (cal.get(Calendar.MINUTE) / 60.0) + (cal.get(Calendar.SECOND) / 3600.0)
    int day = cal.get(Calendar.DAY_OF_MONTH)
    int month = cal.get(Calendar.MONTH) + 1
    int year = cal.get(Calendar.YEAR)

    if (month <= 2) {
        year -= 1
        month += 12
    }
    int A = (int)(year / 100)
    int B = 2 - A + (int)(A / 4)
    double jd = (int)(365.25 * (year + 4716)) + (int)(30.6001 * (month + 1)) + day + (hour / 24.0) + B - 1524.5
    double d = jd - 2451545.0

    double g = 357.529 + 0.98560028 * d
    double q = 280.459 + 0.98564736 * d
    double L = q + 1.915 * Math.sin(Math.toRadians(g)) + 0.020 * Math.sin(Math.toRadians(2 * g))
    double e = 23.439 - 0.00000036 * d

    double sin_delta = Math.sin(Math.toRadians(e)) * Math.sin(Math.toRadians(L))
    double delta = Math.toDegrees(Math.asin(sin_delta))
    double ra = Math.toDegrees(Math.atan2(Math.cos(Math.toRadians(e)) * Math.sin(Math.toRadians(L)), Math.cos(Math.toRadians(L))))

    double gst = 280.46061837 + 360.98564736629 * d
    double lst = gst + locLon
    double H = lst - ra

    double latRad = Math.toRadians(locLat)
    double deltaRad = Math.toRadians(delta)
    double hRad = Math.toRadians(H)

    double sin_alt = Math.sin(latRad) * Math.sin(deltaRad) + Math.cos(latRad) * Math.cos(deltaRad) * Math.cos(hRad)
    sin_alt = Math.max(-1.0, Math.min(1.0, sin_alt))
    double sAlt = Math.toDegrees(Math.asin(sin_alt))

    double cos_alt = Math.cos(Math.toRadians(sAlt))
    double az = 0.0
    if (Math.abs(cos_alt) > 0.0001) {
        double cos_az = (Math.sin(deltaRad) - Math.sin(latRad) * sin_alt) / (Math.cos(latRad) * cos_alt)
        cos_az = Math.max(-1.0, Math.min(1.0, cos_az))
        az = Math.toDegrees(Math.acos(cos_az))
        if (Math.sin(hRad) > 0) az = 360.0 - az
    } else {
        az = (locLat > 0) ? 180.0 : 0.0
    }

    az = (az % 360.0 + 360.0) % 360.0

    BigDecimal finalSunAltitude = BigDecimal.valueOf(sAlt).setScale(precision, java.math.RoundingMode.HALF_UP)
    BigDecimal finalSunAzimuth = BigDecimal.valueOf(az).setScale(precision, java.math.RoundingMode.HALF_UP)

    logTrace "calcSunPosition: Solar Altitude computed as ${finalSunAltitude}°, Azimuth as ${finalSunAzimuth}°"

    sendIfChanged(name: "currentSunAltitude", value: finalSunAltitude)
    sendIfChanged(name: "currentSunAzimuth", value: finalSunAzimuth)
    sendIfChanged(name: "currentSunAltitudeText", value: "${finalSunAltitude}°")
    sendIfChanged(name: "currentSunAzimuthText", value: "${finalSunAzimuth}°")

    state.currentSunAltitude = finalSunAltitude
    return finalSunAltitude
}

private BigDecimal calcMoonPosition() {
    int precision = (settings.precisionSunMoonAngles ?: "0").toInteger()
    BigDecimal locLat = state.usedLatitude != null ? state.usedLatitude.toBigDecimal() : location?.latitude
    BigDecimal locLon = state.usedLongitude != null ? state.usedLongitude.toBigDecimal() : location?.longitude

    if (locLat == null || locLon == null) {
        logWarn "calcMoonPosition: Latitude or Longitude coordinates are unavailable."
        return 0.0
    }

    Calendar cal = Calendar.getInstance(TimeZone.getTimeZone("UTC"))
    double hour = cal.get(Calendar.HOUR_OF_DAY) + (cal.get(Calendar.MINUTE) / 60.0) + (cal.get(Calendar.SECOND) / 3600.0)
    int day = cal.get(Calendar.DAY_OF_MONTH)
    int month = cal.get(Calendar.MONTH) + 1
    int year = cal.get(Calendar.YEAR)

    if (month <= 2) {
        year -= 1
        month += 12
    }
    int A = (int)(year / 100)
    int B = 2 - A + (int)(A / 4)
    double jd = (int)(365.25 * (year + 4716)) + (int)(30.6001 * (month + 1)) + day + (hour / 24.0) + B - 1524.5
    double d = jd - 2451545.0

    double L = 218.316 + 13.176396 * d
    double M = 134.963 + 13.064993 * d
    double F = 93.272 + 13.229350 * d

    double lRad = Math.toRadians(L + 6.289 * Math.sin(Math.toRadians(M)))
    double bRad = Math.toRadians(5.128 * Math.sin(Math.toRadians(F)))

    double e = Math.toRadians(23.439 - 0.00000036 * d)

    double sin_dec = Math.sin(bRad) * Math.cos(e) + Math.cos(bRad) * Math.sin(e) * Math.sin(lRad)
    sin_dec = Math.max(-1.0, Math.min(1.0, sin_dec))
    double decRad = Math.asin(sin_dec)

    double y = Math.sin(lRad) * Math.cos(e) - Math.tan(bRad) * Math.sin(e)
    double x = Math.cos(lRad)
    double raDeg = Math.toDegrees(Math.atan2(y, x))

    double gst = 280.46061837 + 360.98564736629 * d
    double lst = gst + locLon
    double H = lst - raDeg

    double latRad = Math.toRadians(locLat)
    double hRad = Math.toRadians(H)

    double sin_alt = Math.sin(latRad) * Math.sin(decRad) + Math.cos(latRad) * Math.cos(decRad) * Math.cos(hRad)
    sin_alt = Math.max(-1.0, Math.min(1.0, sin_alt))
    double mAlt = Math.toDegrees(Math.asin(sin_alt))

    double cos_alt = Math.cos(Math.toRadians(mAlt))
    double az = 0.0
    if (Math.abs(cos_alt) > 0.0001) {
        double cos_az = (Math.sin(decRad) - Math.sin(latRad) * sin_alt) / (Math.cos(latRad) * cos_alt)
        cos_az = Math.max(-1.0, Math.min(1.0, cos_az))
        az = Math.toDegrees(Math.acos(cos_az))
        if (Math.sin(hRad) > 0) az = 360.0 - az
    } else {
        az = (locLat > 0) ? 180.0 : 0.0
    }

    az = (az % 360.0 + 360.0) % 360.0

    BigDecimal finalMoonAltitude = BigDecimal.valueOf(mAlt).setScale(precision, java.math.RoundingMode.HALF_UP)
    BigDecimal finalMoonAzimuth = BigDecimal.valueOf(az).setScale(precision, java.math.RoundingMode.HALF_UP)

    logTrace "calcMoonPosition: Lunar Altitude computed as ${finalMoonAltitude}°, Azimuth as ${finalMoonAzimuth}°"

    sendIfChanged(name: "currentMoonAltitude", value: finalMoonAltitude)
    sendIfChanged(name: "currentMoonAzimuth", value: finalMoonAzimuth)
    sendIfChanged(name: "currentMoonAltitudeText", value: "${finalMoonAltitude}°")
    sendIfChanged(name: "currentMoonAzimuthText", value: "${finalMoonAzimuth}°")

    state.currentMoonAltitude = finalMoonAltitude
    return finalMoonAltitude
}

private void calcCurrentTwilight() {
    if (state.todaySunriseEpoch && state.todaySunsetEpoch) {
        long twilightBeginEpoch = (state.todaySunriseEpoch as Long) - 1440L
        long twilightEndEpoch   = (state.todaySunsetEpoch  as Long) + 1440L
        logDebug "Calculated Twilight Epochs -> Begin: ${twilightBeginEpoch}, End: ${twilightEndEpoch}"

        sendIfChanged(name: "currentTwilightBeginTime", value: twilightBeginEpoch)
        sendIfChanged(name: "currentTwilightEndTime", value: twilightEndEpoch)
        state.twilightBeginEpoch = twilightBeginEpoch
        state.twilightEndEpoch   = twilightEndEpoch
    } else {
        logWarn "calcCurrentTwilight skipped: Missing todaySunriseEpoch or todaySunsetEpoch in state."
    }
}

private void calcBetwixtState(BigDecimal sunAltitude, long liveSunrise = 0, long liveSunset = 0) {
    String sliceText = "fully night time"
    long currentEpoch = (now() / 1000L)
    
    long sunriseEpoch = (liveSunrise > 0) ? liveSunrise : (state.todaySunriseEpoch ?: 0)
    long sunsetEpoch = (liveSunset > 0) ? liveSunset : (state.todaySunsetEpoch ?: 0)
    
    boolean isTwilightAngle = (sunAltitude >= -6.0 && sunAltitude < -0.833)
    boolean isSunUp = (sunAltitude >= -0.833)
    
    if (sunriseEpoch > 0 && sunsetEpoch > 0) {
        long midDayEpoch = sunriseEpoch + ((sunsetEpoch - sunriseEpoch) / 2)
        
        try {
            sendIfChanged(name: "currentSolarNoonTime", value: midDayEpoch)
            state.solarNoonEpoch = midDayEpoch
        } catch (Exception e) {
            logError "Exception occurred while calculating currentSolarNoonTime: ${e.message}"
        }
        if (currentEpoch < midDayEpoch) {
            sliceText = isTwilightAngle ? "between twilight and sunrise" : (isSunUp ? "between sunrise and noon" : sliceText)
        } else {
            sliceText = isSunUp ? "between noon and sunset" : (isTwilightAngle ? "between sunset and twilight" : sliceText)
        }
    } else {
        sliceText = isTwilightAngle ? "between twilight and sunrise" : (isSunUp ? "between sunrise and noon" : sliceText)
    }

    sendIfChanged(name: "betwixt", value: sliceText)
    logDebug "Calculated betwixt slice: ${sliceText} (Current Sun Altitude: ${sunAltitude}°)"
}

private void calcIsDayState(BigDecimal sunAltitude) {
    String isDayText = (sunAltitude != null && sunAltitude >= -0.833) ? "true" : "false"
    sendIfChanged(name: "currentIsDay", value: isDayText)
    logTrace "Calculated currentIsDay: ${isDayText}"
}

private BigDecimal calcCurrentIlluminance(BigDecimal sunAltitude, def liveClouds = null) {
    logDebug "Calculating dynamic estimated outdoor illuminance..."
    
    def cloudPctVal = (liveClouds != null) ? liveClouds : (state.lastOwmPayload?.current?.clouds != null ? state.lastOwmPayload.current.clouds : device.currentValue("currentCloudPCT"))
    
    if (cloudPctVal == null || sunAltitude == null) {
        if (state.lastRawLux != null) {
            BigDecimal convertedSaved = convertIlluminance(state.lastRawLux.toBigDecimal())
            String targetUnitSaved = settings.illuminanceUnit ?: "lx"
            String illumCapUnitSaved = getCapabilityUnit(targetUnitSaved)
            if (targetUnitSaved == "lx" && convertedSaved > 120000) convertedSaved = 120000
            sendIfChanged(name: "currentIlluminance", value: convertedSaved)
            sendIfChanged(name: "illuminance", value: convertedSaved, unit: illumCapUnitSaved)
            return convertedSaved
        }
        logDebug "calcCurrentIlluminance postponed: Waiting for cloud percentage or sun altitude data."
        return null
    }

    double alt
    double rawClouds

    try {
        alt = sunAltitude.toDouble()
        rawClouds = cloudPctVal.toDouble()
    } catch (Exception e) {
        logWarn "calcCurrentIlluminance skipped: Invalid numeric input (Altitude: ${sunAltitude}, Clouds: ${cloudPctVal})"
        return null
    }

    double clouds = Math.max(0.0d, Math.min(100.0d, rawClouds))
    double clearSkyLux = 0.0

    // 1. Solar Elevation Illuminance Model (Anchored Civil Twilight Exponential Decay to Horizon + Daylight Power Curve)
    if (alt > 0.0) {
        // Direct Sun + Clear Sky Skylight anchored at 400 lx (horizon) up to 120,000 lx (zenith)
        double radAlt = Math.toRadians(alt)
        clearSkyLux = 400.0d + (120000.0d - 400.0d) * Math.pow(Math.sin(radAlt), 1.25d)
    } else if (alt >= -6.0) {
        // Civil Twilight Exponential Decay (400 lx at 0° down to ~2.5 lx at -6°)
        clearSkyLux = 400.0d * Math.exp(0.85d * alt)
    } else {
        // Nighttime (Astronomical / Nautical darkness)
        clearSkyLux = 0.0d
    }

    // 2. Non-Linear Cloud Transmittance Attenuation
    // 0% clouds = 100% transmission; 100% clouds = 20% transmission (diffuse overcast daylight)
    double cloudTransmittance = 0.20d + (0.80d * Math.pow((100.0d - clouds) / 100.0d, 1.5d))
    
    // 3. Final Attenuated Outdoor Lux
    double attenuatedLux = clearSkyLux * cloudTransmittance
    
    BigDecimal rawCalculatedLux = BigDecimal.valueOf(attenuatedLux)
    state.lastRawLux = rawCalculatedLux
    BigDecimal finalValue = convertIlluminance(rawCalculatedLux)

    String targetUnit = settings.illuminanceUnit ?: "lx"
    String illumCapUnit = getCapabilityUnit(targetUnit)
    if (targetUnit == "lx" && finalValue > 120000) finalValue = 120000
    
    logDebug "Illuminance Parsed: ${finalValue} ${targetUnit} (Estimated Base Lux: ${rawCalculatedLux.setScale(0, java.math.RoundingMode.HALF_UP)} lx)"

    sendIfChanged(name: "currentIlluminance", value: finalValue)
    sendIfChanged(name: "illuminance", value: finalValue, unit: illumCapUnit)
    return finalValue
}

private void calcTextValue(BigDecimal freshLux = null, BigDecimal freshTemp = null, BigDecimal freshPress = null, BigDecimal freshWind = null, BigDecimal freshHum = null, Map currentMap = [:], Map todayMap = [:], Map tomMap = [:], Map tdaMap = [:]) {
    logDebug "Generating formatted text attributes with unit suffixes..."

    String tUnit = getTempSuffix()
    String pSuffix = getPressureSuffix()
    String pUnitWithSpace = (pSuffix == "") ? "" : " ${pSuffix}"
    String wSuffix = getWindSuffix()
    String wUnit = (wSuffix == "") ? "" : " ${wSuffix}"
    String iUnit = getIlluminanceSuffix()
    String hRawUnit = getHumiditySuffix()
    String hUnit = (hRawUnit in ["g/m³", "g/kg³"]) ? " ${hRawUnit}" : hRawUnit

    // 1. Temperature Text Formatting
    def tempVal = (freshTemp != null) ? freshTemp : ((currentMap && currentMap.temp != null) ? convertKelvin(currentMap.temp) : device.currentValue("currentTemperature"))
    if (tempVal != null) sendIfChanged(name: "currentTemperatureText", value: "${tempVal}${tUnit}")

    // 2. Pressure Text Formatting
    def pressVal = (freshPress != null) ? freshPress : ((currentMap && currentMap.pressure != null) ? convertPressure(currentMap.pressure) : device.currentValue("currentPressure"))
    if (pressVal != null) sendIfChanged(name: "currentPressureText", value: "${pressVal}${pUnitWithSpace}")

    // 3. Wind Speed Text Formatting
    def windTargets = [
        [prefix: "current", val: freshWind, map: currentMap],
        [prefix: "today",   val: null,      map: todayMap],
        [prefix: "tom",     val: null,      map: tomMap],
        [prefix: "tda",     val: null,      map: tdaMap]
    ]

    windTargets.each { target ->
        def speedVal = target.val
        if (speedVal == null) {
            speedVal = (target.map && target.map.wind_speed != null) ? convertWindSpeed(target.map.wind_speed) : device.currentValue("${target.prefix}WindSpeed")
        }
        if (speedVal != null) sendIfChanged(name: "${target.prefix}WindSpeedText", value: "${speedVal}${wUnit}")
        
        // Ensure Beaufort classification always receives meters per second (m/s)
        def storedWind = device.currentValue("${target.prefix}WindSpeed")
        if (target.map && target.map.wind_speed != null) {
            sendIfChanged(name: "${target.prefix}WindSpeedDescText", value: getBeaufortText(target.map.wind_speed))
        } else if (storedWind != null) {
            sendIfChanged(name: "${target.prefix}WindSpeedDescText", value: getBeaufortText(convertWindToMs(storedWind)))
        }
    }

    // 4. Illuminance Text Formatting
    def luxVal = (freshLux != null) ? freshLux : device.currentValue("currentIlluminance")
    if (luxVal != null) {
        String spaceI = (iUnit == "") ? "" : " "
        sendIfChanged(name: "currentIlluminanceText", value: "${luxVal}${spaceI}${iUnit}")
    }
    
    // 5. Sun and Moon Angles Formatting
    int sunMoonPrecision = (settings.precisionSunMoonAngles ?: "0").toInteger()
    
    def sunAltVal = device.currentValue("currentSunAltitude")
    if (sunAltVal != null && sunAltVal.toString().isNumber()) {
        BigDecimal formattedAlt = sunAltVal.toBigDecimal().setScale(sunMoonPrecision, java.math.RoundingMode.HALF_UP)
        String altStr = (sunMoonPrecision == 0) ? "${formattedAlt.toBigInteger()}" : "${formattedAlt}"
        sendIfChanged(name: "currentSunAltitudeText", value: "${altStr}°")
    }
    
    def sunAzVal = device.currentValue("currentSunAzimuth")
    if (sunAzVal != null && sunAzVal.toString().isNumber()) {
        BigDecimal formattedAz = sunAzVal.toBigDecimal().setScale(sunMoonPrecision, java.math.RoundingMode.HALF_UP)
        String azStr = (sunMoonPrecision == 0) ? "${formattedAz.toBigInteger()}" : "${formattedAz}"
        sendIfChanged(name: "currentSunAzimuthText", value: "${azStr}°")
    }

    def moonAltVal = device.currentValue("currentMoonAltitude")
    if (moonAltVal != null && moonAltVal.toString().isNumber()) {
        BigDecimal formattedAlt = moonAltVal.toBigDecimal().setScale(sunMoonPrecision, java.math.RoundingMode.HALF_UP)
        String altStr = (sunMoonPrecision == 0) ? "${formattedAlt.toBigInteger()}" : "${formattedAlt}"
        sendIfChanged(name: "currentMoonAltitudeText", value: "${altStr}°")
    }
    
    def moonAzVal = device.currentValue("currentMoonAzimuth")
    if (moonAzVal != null && moonAzVal.toString().isNumber()) {
        BigDecimal formattedAz = moonAzVal.toBigDecimal().setScale(sunMoonPrecision, java.math.RoundingMode.HALF_UP)
        String azStr = (sunMoonPrecision == 0) ? "${formattedAz.toBigInteger()}" : "${formattedAz}"
        sendIfChanged(name: "currentMoonAzimuthText", value: "${azStr}°")
    }

    // 6. Humidity Formatting
    def humVal = (freshHum != null) ? freshHum : ((currentMap && currentMap.humidity != null) ? convertHumidity(currentMap.humidity, currentMap.temp, currentMap.pressure) : device.currentValue("currentHumidity"))
    if (humVal != null) sendIfChanged(name: "currentHumidityText", value: "${humVal}${hUnit}")

    // DATE/TIME PROPERTIES CONSOLIDATED LOOP
    logDebug "Consolidated loop executing for date/time properties..."
    String chosenDTForm = settings.DateTimeForm ?: "1"
    String chosenDateForm = settings.DateForm ?: "1"
    String chosenTimeForm = settings.TimeForm ?: "1"

    device.properties.supportedAttributes.each { attr ->
        String attrName = attr.name
        def epochValue = null
        String formatSelection = "1"
        String textTargetSuffix = ""

        if (attrName.endsWith("DateTime")) {
            epochValue = device.currentValue(attrName)
            formatSelection = chosenDTForm
            textTargetSuffix = "Text"
        } else if (attrName.endsWith("Date")) {
            if (attrName == "todayDate" && todayMap?.dt != null) epochValue = todayMap.dt
            else if (attrName == "tomDate" && tomMap?.dt != null) epochValue = tomMap.dt
            else if (attrName == "tdaDate" && tdaMap?.dt != null) epochValue = tdaMap.dt
            else epochValue = device.currentValue(attrName)
            formatSelection = chosenDateForm
            textTargetSuffix = "Text"
        } else if (attrName.endsWith("Time") && !attrName.contains("DateTime")) {
            if (attrName == "currentSunriseTime" && currentMap?.sunrise != null) epochValue = currentMap.sunrise
            else if (attrName == "currentSunsetTime" && currentMap?.sunset != null) epochValue = currentMap.sunset
            else if (attrName == "todaySunriseTime" && todayMap?.sunrise != null) epochValue = todayMap.sunrise
            else if (attrName == "todaySunsetTime" && todayMap?.sunset != null) epochValue = todayMap.sunset
            else if (attrName == "todayMoonriseTime" && todayMap?.moonrise != null) epochValue = todayMap.moonrise
            else if (attrName == "todayMoonsetTime" && todayMap?.moonset != null) epochValue = todayMap.moonset
            else if (attrName == "tomSunriseTime" && tomMap?.sunrise != null) epochValue = tomMap.sunrise
            else if (attrName == "tomSunsetTime" && tomMap?.sunset != null) epochValue = tomMap.sunset
            else if (attrName == "tomMoonriseTime" && tomMap?.moonrise != null) epochValue = tomMap.moonrise
            else if (attrName == "tomMoonsetTime" && tomMap?.moonset != null) epochValue = tomMap.moonset
            else if (attrName == "tdaSunriseTime" && tdaMap?.sunrise != null) epochValue = tdaMap.sunrise
            else if (attrName == "tdaSunsetTime" && tdaMap?.sunset != null) epochValue = tdaMap.sunset
            else if (attrName == "tdaMoonriseTime" && tdaMap?.moonrise != null) epochValue = tdaMap.moonrise
            else if (attrName == "tdaMoonsetTime" && tdaMap?.moonset != null) epochValue = tdaMap.moonset
            else if (attrName == "currentTwilightBeginTime") epochValue = state.twilightBeginEpoch ?: device.currentValue(attrName)
            else if (attrName == "currentTwilightEndTime") epochValue = state.twilightEndEpoch ?: device.currentValue(attrName)
            else if (attrName == "currentSolarNoonTime") epochValue = state.solarNoonEpoch ?: device.currentValue(attrName)
            else epochValue = device.currentValue(attrName)
            
            formatSelection = chosenTimeForm
            textTargetSuffix = "Text"
        }

        if (epochValue != null && textTargetSuffix != "") {
            String targetAttr = "${attrName}${textTargetSuffix}"
            if (formatSelection == "10") {
                sendIfChanged(name: targetAttr, value: "${epochValue}")
            } else {
                Map formattedMap = convertDateTimeFormat(epochValue, formatSelection)
                String finalVal = (attrName.endsWith("Date")) ? formattedMap.date : ((attrName.endsWith("Time") && !attrName.contains("DateTime")) ? formattedMap.time : formattedMap.dateTime)
                sendIfChanged(name: targetAttr, value: finalVal)
            }
        }
    }

    // Current Wind Summary
    logDebug "Section 11b: Formatting Current Wind Summary Text ..."
    try {
        def windValLocal = (freshWind != null) ? freshWind : ((currentMap && currentMap.wind_speed != null) ? convertWindSpeed(currentMap.wind_speed) : device.currentValue("currentWindSpeed"))
        if (windValLocal != null) {
            String windSpeedText = "${windValLocal}${wUnit}"
            String currentWindSpeedDescText = device.currentValue("currentWindSpeedDescText") ?: "Calm"
            String windDirFull = device.currentValue("currentWindDirFull") ?: "Unknown"
            sendIfChanged(name: "currentWindSummaryText", value: "${currentWindSpeedDescText} from the ${windDirFull} at ${windSpeedText}")
        }
    } catch (Exception e) {
        logError "Exception occurred during currentWindSummaryText generation: ${e.message}"
    }
    
    // Current Weather Summary
    logDebug "Section 12: Formatting Current Weather Summary Text ..."
    try {
        def city = state.usedCity ?: "Local Area"
        def lastUpdatedEpoch = state.lastUpdatedDateTime
        
        String lastUpdatedDate = "--"
        String lastUpdatedTime = "--"
        if (lastUpdatedEpoch != null) {
            if (chosenDateForm == "10") {
                lastUpdatedDate = "${lastUpdatedEpoch}"
            } else {
                lastUpdatedDate = convertDateTimeFormat(lastUpdatedEpoch, chosenDateForm).date
            }
            if (chosenTimeForm == "10") {
                lastUpdatedTime = "${lastUpdatedEpoch}"
            } else {
                lastUpdatedTime = convertDateTimeFormat(lastUpdatedEpoch, chosenTimeForm).time
            }
        }
        
        def cond = device.currentValue("currentConditionTypeDesc") ?: "--"
        
        def temp = (freshTemp != null) ? freshTemp : ((currentMap && currentMap.temp != null) ? convertKelvin(currentMap.temp) : device.currentValue("currentTemperature"))
        def hi = (todayMap && todayMap.temp?.max != null) ? convertKelvin(todayMap.temp.max) : device.currentValue("todayTempMax")
        def lo = (todayMap && todayMap.temp?.min != null) ? convertKelvin(todayMap.temp.min) : device.currentValue("todayTempMin")
        def feels = (currentMap && currentMap.feels_like != null) ? convertKelvin(currentMap.feels_like) : (device.currentValue("currentFeelsLike") ?: temp)
        
        String tempText = (temp != null) ? "${temp}${tUnit}" : "--"
        String hiText = (hi != null) ? "${hi}${tUnit}" : "--"
        String loText = (lo != null) ? "${lo}${tUnit}" : "--"
        String feelsText = (feels != null) ? "${feels}${tUnit}" : "--"
        
        humVal = (freshHum != null) ? freshHum : ((currentMap && currentMap.humidity != null) ? convertHumidity(currentMap.humidity, currentMap.temp, currentMap.pressure) : device.currentValue("currentHumidity"))
        String humText = (humVal != null) ? "${humVal}${hUnit}" : "--"
        
        // Ensure Beaufort classification in summary also receives meters per second (m/s)
        def storedCurWind = device.currentValue("currentWindSpeed")
        String windStrengthText = "Unknown"
        if (currentMap && currentMap.wind_speed != null) {
            windStrengthText = getBeaufortText(currentMap.wind_speed)
        } else if (storedCurWind != null) {
            windStrengthText = getBeaufortText(convertWindToMs(storedCurWind))
        }
        String windDirFull = device.currentValue("currentWindDirFull") ?: "Unknown"
        
        def windValLocal = (freshWind != null) ? freshWind : ((currentMap && currentMap.wind_speed != null) ? convertWindSpeed(currentMap.wind_speed) : storedCurWind)
        String windSpeedText = (windValLocal != null) ? "${windValLocal}${wUnit}" : "--"
        
        def popRaw = (todayMap && todayMap.pop != null) ? todayMap.pop : (device.currentValue("todayPOP") ?: 0)
        int popPct = (popRaw.toBigDecimal() * 100).intValue()
        
        String visibilityText = device.currentValue("currentVisibilityText") ?: "--"
        String alertVal = device.currentValue("currentAlert") ?: "No active alerts"
        
        String alertSentence = (alertVal != "No active alerts" && alertVal != "N/A" && alertVal != "") ? "Active alerts for ${alertVal} exist for this area." : "No active alerts exist for this area."

        String summary = "Weather summary for ${city} updated at ${lastUpdatedTime} on ${lastUpdatedDate}. " +
                         "Expect ${cond} with a high of ${hiText} and a low of ${loText}. " +
                         "Humidity is ${humText} and the current temperature is ${tempText}. " +
                         "The temperature feels like it is ${feelsText}. " +
                         "Wind: ${windStrengthText} from the ${windDirFull} at ${windSpeedText}. " +
                         "There is a ${popPct}% chance of precipitation. " +
                         "Visibility is around ${visibilityText}. " +
                         "${alertSentence}"

        sendIfChanged(name: "currentWeatherSummaryText", value: summary)
    } catch (Exception e) {
        logError "Exception occurred during currentWeatherSummaryText generation: ${e.message}"
    }
}

private String getBeaufortText(def rawMsVal) {
    double ms = rawMsVal?.toDouble() ?: 0.0
    if (ms < 0.3)   return "Calm"
    if (ms <= 1.5)  return "Light Air"
    if (ms <= 3.3)  return "Light Breeze"
    if (ms <= 5.4)  return "Gentle Breeze"
    if (ms <= 10.7) return "Moderate Breeze"
    if (ms <= 13.8) return "Strong Breeze"
    if (ms <= 17.1) return "Near Gale"
    if (ms <= 20.7) return "Gale"
    if (ms <= 24.4) return "Severe Gale"
    if (ms <= 28.4) return "Storm"
    if (ms <= 32.6) return "Violent Storm"
    return "Hurricane"
}

private void calcLonLatCityState() {
    String currentCity = settings.overrideCity ?: ""
    BigDecimal currentLat = settings.overrideLatitude ? settings.overrideLatitude.toBigDecimal() : null
    BigDecimal currentLon = settings.overrideLongitude ? settings.overrideLongitude.toBigDecimal() : null

    Boolean settingsChanged = (currentCity != state.lastOverrideCity || currentLat != state.lastOverrideLatitude || currentLon != state.lastOverrideLongitude)
    Boolean hasCachedData = (state.usedCity && state.usedLatitude != null && state.usedLongitude != null)

    if (!settingsChanged && hasCachedData) {
        logDebug "Coordinates and city are unchanged and cached. Skipping geo lookup."
        return
    }

    String usedCity = ""
    BigDecimal usedLatitude = 0.0
    BigDecimal usedLongitude = 0.0

    if (currentCity && currentCity.trim() != "") {
        logDebug "Scenario 1: overrideCity provided ('${currentCity}'). Running Direct Geo-Lookup."
        String encodedCity = URLEncoder.encode(currentCity.trim(), "UTF-8")
        String geoUrl = "https://api.openweathermap.org/geo/1.0/direct?q=${encodedCity}&limit=1&appid=${apiKey}"
		if (!settings.aPIKeyExposedEnable) {
			logDebug "Polling OpenWeatherMap GEO via URL: ${geoUrl.replaceAll(/appid=[^&]+/, 'appid=***')}"
		} else {
			logDebug "Polling OpenWeatherMap GEO via URL: ${geoUrl}"
		}
        
        def params = [uri: geoUrl, contentType: "application/json", timeout: 10]
        try {
            httpGet(params) { response ->
                if (response.status == 200 && response.data && response.data.size() > 0) {
                    def locationData = response.data[0]
                    usedCity = locationData.name ?: currentCity
                    usedLatitude = locationData.lat ? locationData.lat.toBigDecimal() : 0.0
                    usedLongitude = locationData.lon ? locationData.lon.toBigDecimal() : 0.0
                    logDebug "Direct Geo-Lookup Success -> City: ${usedCity}, Lat: ${usedLatitude}, Lon: ${usedLongitude}"
                } else {
                    logWarn "Direct Geo-Lookup returned no results. Falling back to configurations."
                }
            }
        } catch (Exception e) {
            logError "Exception occurred during Direct Geo-Lookup execution: ${e.message}"
        }
    } else {
        logDebug "Scenario 2: No overrideCity provided. Evaluating coordinate inputs or Hub configuration."
        usedLatitude = currentLat ?: location?.latitude?.toBigDecimal()
        usedLongitude = currentLon ?: location?.longitude?.toBigDecimal()
        
        if (usedLatitude && usedLongitude && apiKey) {
            logDebug "Attempting Reverse Geo-Lookup using Lat: ${usedLatitude}, Lon: ${usedLongitude}"
            String reverseGeoUrl = "https://api.openweathermap.org/geo/1.0/reverse?lat=${usedLatitude}&lon=${usedLongitude}&limit=1&appid=${apiKey}"
            def params = [uri: reverseGeoUrl, contentType: "application/json", timeout: 10]
            try {
                httpGet(params) { response ->
                    if (response.status == 200 && response.data && response.data.size() > 0) {
                        usedCity = response.data[0].name ?: "Local Area"
                        logDebug "Reverse Geo-Lookup Success -> City resolved: ${usedCity}"
                    } else {
                        logWarn "Reverse Geo-Lookup returned empty results. Defaulting city name."
                        usedCity = "Local Area"
                    }
                }
            } catch (Exception e) {
                logError "Exception occurred during Reverse Geo-Lookup execution: ${e.message}"
                usedCity = "Local Area"
            }
        } else {
            usedCity = "Local Area"
        }
    }

    if (!usedLatitude || usedLatitude == 0.0) {
        usedLatitude = currentLat ?: location?.latitude?.toBigDecimal() ?: 0.0
    }
    if (!usedLongitude || usedLongitude == 0.0) {
        usedLongitude = currentLon ?: location?.longitude?.toBigDecimal() ?: 0.0
    }
    if (!usedCity || usedCity.trim() == "") {
        usedCity = "Local Area"
    }

    state.usedCity = usedCity
    state.usedLatitude = usedLatitude
    state.usedLongitude = usedLongitude
    
    state.lastOverrideCity = currentCity
    state.lastOverrideLatitude = currentLat
    state.lastOverrideLongitude = currentLon
}

private void sendIfChanged(Map args) {
    if (!args || !args.name) return

    String attrName = args.name as String
    // These are the four dashboard HTML attributes built by generateTiles().
    boolean isTileAttribute = (attrName in ["currentTile", "3DayForecastTile", "currentAlertTile", "currentMoonPhaseTile"])
    if (owmRuntimeMetrics?.active == true) {
        owmRuntimeMetrics.checks = ((owmRuntimeMetrics.checks ?: 0L) as long) + 1L
        Map checkCounts = (owmRuntimeMetrics.checkAttributes instanceof Map) ? owmRuntimeMetrics.checkAttributes : [:]
        checkCounts[attrName] = ((checkCounts[attrName] ?: 0L) as long) + 1L
        owmRuntimeMetrics.checkAttributes = checkCounts
        if (isTileAttribute) {
            owmRuntimeMetrics.tileChecks = ((owmRuntimeMetrics.tileChecks ?: 0L) as long) + 1L
        } else {
            owmRuntimeMetrics.weatherChecks = ((owmRuntimeMetrics.weatherChecks ?: 0L) as long) + 1L
        }
    }

    def currentStateObj = device.currentState(attrName)
    String oldVal = currentStateObj?.value?.toString()
    String oldUnit = currentStateObj?.unit?.toString() ?: ""
    String newVal = args.value != null ? args.value.toString() : ""
    String newUnit = (args.containsKey("unit") && args.unit != null) ? args.unit.toString() : ""

    boolean valueChanged = (oldVal != newVal)
    boolean unitChanged = args.containsKey("unit") && (oldUnit != newUnit)

    if (valueChanged || unitChanged) {
        Map eventMap = [name: attrName, value: args.value, descriptionText: "Attribute ${attrName} changed to ${args.value}${newUnit ? ' ' + newUnit : ''}"]
        if (args.containsKey("unit")) eventMap.unit = newUnit
        sendEvent(eventMap)
        if (owmRuntimeMetrics?.active == true) {
            owmRuntimeMetrics.events = ((owmRuntimeMetrics.events ?: 0L) as long) + 1L
            Map counts = (owmRuntimeMetrics.attributes instanceof Map) ? owmRuntimeMetrics.attributes : [:]
            counts[attrName] = ((counts[attrName] ?: 0L) as long) + 1L
            owmRuntimeMetrics.attributes = counts
            if (isTileAttribute) {
                owmRuntimeMetrics.tileEvents = ((owmRuntimeMetrics.tileEvents ?: 0L) as long) + 1L
            } else {
                owmRuntimeMetrics.weatherEvents = ((owmRuntimeMetrics.weatherEvents ?: 0L) as long) + 1L
            }
        }
        logDebug "Event triggered: ${attrName} -> ${args.value}${newUnit ? ' (' + newUnit + ')' : ''}"
    } else if (isTileAttribute && owmRuntimeMetrics?.active == true) {
        // Tile check was made, but the generated HTML was byte-for-byte identical.
        owmRuntimeMetrics.tileSuppressions = ((owmRuntimeMetrics.tileSuppressions ?: 0L) as long) + 1L
    }
}

private Map lookupConditionDetails(Integer code) {
    def conditions = [
        // Thunderstorms
        200: [type: "Thunderstorm", desc: "Thunderstorm with Light Rain", altDay: "38.png", altNight: "47.png"],
        201: [type: "Thunderstorm", desc: "Thunderstorm with Rain", altDay: "38.png", altNight: "47.png"],
        202: [type: "Thunderstorm", desc: "Thunderstorm with Heavy Rain", altDay: "38.png", altNight: "47.png"],
        210: [type: "Thunderstorm", desc: "Light Thunderstorm", altDay: "38.png", altNight: "47.png"],
        211: [type: "Thunderstorm", desc: "Thunderstorm", altDay: "38.png", altNight: "47.png"],
        212: [type: "Thunderstorm", desc: "Heavy Thunderstorm", altDay: "38.png", altNight: "47.png"],
        221: [type: "Thunderstorm", desc: "Ragged Thunderstorm", altDay: "38.png", altNight: "47.png"],
        230: [type: "Thunderstorm", desc: "Thunderstorm with Light Drizzle", altDay: "38.png", altNight: "47.png"],
        231: [type: "Thunderstorm", desc: "Thunderstorm with Drizzle", altDay: "38.png", altNight: "47.png"],
        232: [type: "Thunderstorm", desc: "Thunderstorm with Heavy Drizzle", altDay: "38.png", altNight: "47.png"],

        // Drizzle
        300: [type: "Drizzle", desc: "Light Intensity Drizzle", altDay: "9.png", altNight: "9.png"],
        301: [type: "Drizzle", desc: "Drizzle", altDay: "9.png", altNight: "9.png"],
        302: [type: "Drizzle", desc: "Heavy Intensity Drizzle", altDay: "9.png", altNight: "9.png"],
        310: [type: "Drizzle", desc: "Light Intensity Drizzle Rain", altDay: "9.png", altNight: "9.png"],
        311: [type: "Drizzle", desc: "Drizzle Rain", altDay: "9.png", altNight: "9.png"],
        312: [type: "Drizzle", desc: "Heavy Intensity Drizzle Rain", altDay: "9.png", altNight: "9.png"],
        313: [type: "Drizzle", desc: "Shower Rain and Drizzle", altDay: "9.png", altNight: "9.png"],
        314: [type: "Drizzle", desc: "Heavy Shower Rain and Drizzle", altDay: "9.png", altNight: "9.png"],
        321: [type: "Drizzle", desc: "Shower Drizzle", altDay: "9.png", altNight: "9.png"],

        // Rain
        500: [type: "Rain", desc: "Light Rain", altDay: "39.png", altNight: "9.png"],
        501: [type: "Rain", desc: "Moderate Rain", altDay: "39.png", altNight: "11.png"],
        502: [type: "Rain", desc: "Heavy Intensity Rain", altDay: "39.png", altNight: "11.png"],
        503: [type: "Rain", desc: "Very Heavy Rain", altDay: "39.png", altNight: "11.png"],
        504: [type: "Rain", desc: "Extreme Rain", altDay: "39.png", altNight: "11.png"],
        511: [type: "Rain", desc: "Freezing Rain", altDay: "39.png", altNight: "11.png"],
        520: [type: "Rain", desc: "Light Intensity Shower Rain", altDay: "39.png", altNight: "9.png"],
        521: [type: "Rain", desc: "Shower Rain", altDay: "39.png", altNight: "11.png"],
        522: [type: "Rain", desc: "Heavy Intensity Shower Rain", altDay: "39.png", altNight: "11.png"],
        531: [type: "Rain", desc: "Ragged Shower Rain", altDay: "39.png", altNight: "9.png"],

        // Snow
        600: [type: "Snow", desc: "Light Snow", altDay: "13.png", altNight: "13.png"],
        601: [type: "Snow", desc: "Snow", altDay: "14.png", altNight: "14.png"],
        602: [type: "Snow", desc: "Heavy Snow", altDay: "16.png", altNight: "16.png"],
        611: [type: "Snow", desc: "Sleet", altDay: "18.png", altNight: "18.png"],
        612: [type: "Snow", desc: "Light Shower Sleet", altDay: "18.png", altNight: "18.png"],
        613: [type: "Snow", desc: "Shower Sleet", altDay: "18.png", altNight: "18.png"],
        615: [type: "Snow", desc: "Light Rain and Snow", altDay: "5.png", altNight: "5.png"],
        616: [type: "Snow", desc: "Rain and Snow", altDay: "5.png", altNight: "5.png"],
        620: [type: "Snow", desc: "Light Shower Snow", altDay: "13.png", altNight: "13.png"],
        621: [type: "Snow", desc: "Shower Snow", altDay: "14.png", altNight: "14.png"],
        622: [type: "Snow", desc: "Heavy Shower Snow", altDay: "16.png", altNight: "16.png"],

        // Atmosphere
        701: [type: "Atmosphere", desc: "Mist", altDay: "20.png", altNight: "20.png"],
        711: [type: "Atmosphere", desc: "Smoke", altDay: "20.png", altNight: "20.png"],
        721: [type: "Atmosphere", desc: "Haze", altDay: "21.png", altNight: "21.png"],
        731: [type: "Atmosphere", desc: "Sand/Dust Whirls", altDay: "19.png", altNight: "19.png"],
        741: [type: "Atmosphere", desc: "Fog", altDay: "20.png", altNight: "20.png"],
        751: [type: "Atmosphere", desc: "Sand", altDay: "19.png", altNight: "19.png"],
        761: [type: "Atmosphere", desc: "Dust", altDay: "19.png", altNight: "19.png"],
        762: [type: "Atmosphere", desc: "Volcanic Ash", altDay: "19.png", altNight: "19.png"],
        771: [type: "Atmosphere", desc: "Squalls", altDay: "24.png", altNight: "24.png"],
        781: [type: "Atmosphere", desc: "Tornado", altDay: "24.png", altNight: "24.png"],

        // Clear & Clouds
        800: [type: "Clear",  desc: "Clear Sky", altDay: "32.png", altNight: "31.png"],
        801: [type: "Clouds", desc: "Few Clouds: 11-25%", altDay: "34.png", altNight: "29.png"],
        802: [type: "Clouds", desc: "Scattered Clouds: 25-50%", altDay: "30.png", altNight: "30.png"],
        803: [type: "Clouds", desc: "Broken Clouds: 51-84%", altDay: "28.png", altNight: "27.png"],
        804: [type: "Clouds", desc: "Overcast Clouds: 85-100%", altDay: "26.png", altNight: "26.png"]
    ]
    return conditions[code] ?: [type: "Unknown", desc: "Unknown Condition", altDay: "unknown.png", altNight: "unknown.png"]
}

void disableDebugLogging() {
    logInfo "30 minutes have elapsed. Automatically disabling debug logging."
    device.updateSetting("logDebugEnable", [type: "bool", value: false])
}

private void logMessage(String level, String msg) {
    if (settings["log${level.capitalize()}Enable"] == true) {
        log."${level}" "OpenWeatherMap Driver${level == 'warn' ? ' WARNING' : level == 'error' ? ' ERROR' : ''}: ${msg}"
    }
}

private void logInfo(String msg)  { logMessage("info", msg) }
private void logDebug(String msg) { logMessage("debug", msg) }
private void logTrace(String msg) { logMessage("trace", msg) }
private void logWarn(String msg)  { logMessage("warn", msg) }
private void logError(String msg) { logMessage("error", msg) }