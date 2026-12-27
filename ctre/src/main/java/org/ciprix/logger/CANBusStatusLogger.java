package org.ciprix.logger;

import com.ctre.phoenix6.CANBus;
import edu.wpi.first.wpilibj.smartdashboard.SmartDashboard;
import org.littletonrobotics.junction.Logger;

public class CANBusStatusLogger {
  private final CANBus bus;
  private final String key;

  public CANBusStatusLogger(String name) {
    bus = new CANBus(name);
    key = "CANBusStatus/" + bus.getName();
  }

  public void logStatus() {
    var status = bus.getStatus();
    Logger.recordOutput(key, status.Status);
    SmartDashboard.putString(key, status.Status.getName());
  }
}
