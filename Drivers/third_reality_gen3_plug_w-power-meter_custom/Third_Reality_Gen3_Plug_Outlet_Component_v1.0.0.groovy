/**
 * Changelog:
 * v1.0.0  12/17/26    jshimota    Initial metered child component driver for Dual Plug endpoints.
 **/
static String version() { return '1.0.0' }

/**
 * Third Reality Gen3 Plug Outlet Component
 * Hubitat child component driver for one outlet of the Gen 3 Dual Plug.
 * The parent driver owns Zigbee communication and publishes endpoint-specific telemetry.
 **/
metadata {
    definition(name: "Third Reality Gen3 Plug Outlet Component", namespace: "jshimota", author: "James Shimota") {
        capability "Actuator"
        capability "Outlet"
        capability "Sensor"
        capability "Switch"
        capability "Refresh"
        capability "Current Meter"
        capability "Energy Meter"
        capability "Power Meter"
        capability "Voltage Measurement"
        attribute "frequency", "number"
        attribute "powerFactor", "number"
        attribute "amperageText", "string"
        attribute "energyText", "string"
        attribute "powerText", "string"
        attribute "voltageText", "string"
    }
}

void installed() {
    if (device.currentValue("switch") == null) sendEvent(name: "switch", value: "off", isStateChange: false)
    if (device.currentValue("power") == null) sendEvent(name: "power", value: 0.0G, unit: "W", isStateChange: false)
    if (device.currentValue("energy") == null) sendEvent(name: "energy", value: 0.0G, unit: "kWh", isStateChange: false)
    if (device.currentValue("amperage") == null) sendEvent(name: "amperage", value: 0.0G, unit: "A", isStateChange: false)
    if (device.currentValue("voltage") == null) sendEvent(name: "voltage", value: 0, unit: "V", isStateChange: false)
}

List<String> on() { return parent.componentOn(this) ?: [] }
List<String> off() { return parent.componentOff(this) ?: [] }
List<String> refresh() { return parent.componentRefresh(this) ?: [] }
