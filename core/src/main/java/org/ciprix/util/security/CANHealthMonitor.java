package org.ciprix.util.security;

import java.util.Arrays;
import java.util.List;
import java.util.function.BooleanSupplier;
import org.littletonrobotics.junction.Logger;

/**
 * Monitors CAN bus health by checking devices in physical connection order.
 *
 * <p>This class does NOT determine actual CAN topology. It assumes the user provides devices
 * ordered according to the physical CAN chain.
 *
 * <p>If a device is disconnected, the monitor logs the most likely failure point (before or between
 * devices).
 */
public class CANHealthMonitor {

  private final List<CANDeviceStatus> devices;
  private final String healthyKey;
  private final String faultMessageKey;
  private final String[] connectedKeys;

  /**
   * Creates a CAN health monitor using the physical connection order.
   *
   * @param devices Devices ordered according to the physical CAN chain
   */
  public CANHealthMonitor(String canName, CANDeviceStatus... devices) {
    this.devices = Arrays.asList(devices);
    // Keys built once: checkHealth() runs every cycle.
    this.healthyKey = "CAN/" + canName + "/Healthy/";
    this.faultMessageKey = "CAN/" + canName + "/FaultMessage/";
    this.connectedKeys = new String[devices.length];
    for (int i = 0; i < devices.length; i++) {
      connectedKeys[i] = "CAN/" + canName + "/Devices/" + devices[i].deviceName + "/Connected";
    }
  }

  /**
   * Checks CAN bus health and logs results to AdvantageKit.
   *
   * <p>Call this periodically (e.g., in robotPeriodic).
   */
  public void checkHealth() {
    boolean canHealthy = true;
    String faultMessage = "OK";

    for (int i = 0; i < devices.size(); i++) {
      CANDeviceStatus device = devices.get(i);

      if (!device.connected.getAsBoolean()) {
        canHealthy = false;

        if (i == 0) {
          faultMessage = "CAN failure before " + device.deviceName + " (ID " + device.canId + ")";
        } else {
          CANDeviceStatus previous = devices.get(i - 1);
          faultMessage =
              "CAN failure between "
                  + previous.deviceName
                  + " (ID "
                  + previous.canId
                  + ") and "
                  + device.deviceName
                  + " (ID "
                  + device.canId
                  + ")";
        }
        break;
      }
    }

    // AdvantageKit logging
    Logger.recordOutput(healthyKey, canHealthy);
    Logger.recordOutput(faultMessageKey, faultMessage);

    // Log per-device connectivity
    for (int i = 0; i < devices.size(); i++) {
      Logger.recordOutput(connectedKeys[i], devices.get(i).connected.getAsBoolean());
    }
  }

  /** Represents a device on the CAN bus. */
  public static class CANDeviceStatus {

    public final String deviceName;
    public final int canId;
    public final BooleanSupplier connected;

    public CANDeviceStatus(String deviceName, int canId, BooleanSupplier connected) {
      this.deviceName = deviceName;
      this.canId = canId;
      this.connected = connected;
    }
  }
}
