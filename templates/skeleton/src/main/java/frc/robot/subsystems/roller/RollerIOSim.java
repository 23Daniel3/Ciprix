package frc.robot.subsystems.roller;

import edu.wpi.first.math.system.plant.DCMotor;
import org.ciprix.interfaces.motor.TalonFXMechanismSim;
import org.ciprix.sim.SimMechanism;

/**
 * The simulated roller: the same Talon FX object as on the robot, running in the Phoenix 6 firmware
 * simulation, plus the physics of what it drives.
 */
public class RollerIOSim extends RollerIOTalonFX {
  public RollerIOSim() {
    TalonFXMechanismSim.attach(
        motor, SimMechanism.roller(DCMotor.getKrakenX60(1), 3.0, 0.001).withFriction(0.05, 0.0));
  }
}
