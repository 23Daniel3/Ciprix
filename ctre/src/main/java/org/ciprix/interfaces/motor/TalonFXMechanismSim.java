package org.ciprix.interfaces.motor;

import com.ctre.phoenix6.sim.ChassisReference;
import com.ctre.phoenix6.sim.TalonFXSimState;
import org.ciprix.CiprixSettings;
import org.ciprix.interfaces.motor.advanced.MotorConfig;
import org.ciprix.sim.SimBattery;
import org.ciprix.sim.SimMechanism;
import org.ciprix.util.Report;
import org.ciprix.util.RobotLoop;
import org.ciprix.util.RobotStatus;

/**
 * Connects a real {@link MotorIOTalonFX} to a physics model, so the Phoenix 6 simulated firmware
 * (PID, Motion Magic, limits) drives the mechanism. Only call it in simulation:
 *
 * <pre>{@code
 * TalonFXMechanismSim.attach(
 *     motor, SimMechanism.roller(DCMotor.getKrakenX60(1), 3.0, 0.001));
 * }</pre>
 *
 * <p>It advances once per robot cycle by itself. The sensor is the rotor of the motor, so the
 * gearing of the mechanism should match the position conversion factor of the config, as on the
 * robot. Feedback from a CANcoder is not simulated.
 */
public final class TalonFXMechanismSim {

  private static final double STEP_SECONDS = 0.001;

  private final MotorIOTalonFX motor;
  private final SimMechanism mechanism;
  private final TalonFXSimState state;
  private double lastRotorRotations;
  private int controllerCount = 1;

  private TalonFXMechanismSim(MotorIOTalonFX motor, SimMechanism mechanism) {
    this.motor = motor;
    this.mechanism = mechanism;
    this.state = motor.getTalon().getSimState();
    MotorConfig config = motor.simConfig();
    // Positive for the robot code is positive for the mechanism, whatever the inversion.
    state.Orientation =
        config.inverted
            ? ChassisReference.Clockwise_Positive
            : ChassisReference.CounterClockwise_Positive;
    if (TalonConfigs.isCANcoder(config.feedbackType)) {
      Report.warning(
          "TalonFXMechanismSim: CANcoder feedback is not simulated, position will not move.");
    }
    this.lastRotorRotations = mechanism.getRotorPositionRotations();
    state.setSupplyVoltage(SimBattery.getVoltage());
    SimBattery.addLoad(() -> mechanism.getSupplyCurrentAmps(SimBattery.getVoltage()));
  }

  /** Simulates {@code motor} driving {@code mechanism}, updated every robot cycle. */
  public static TalonFXMechanismSim attach(MotorIOTalonFX motor, SimMechanism mechanism) {
    TalonFXMechanismSim sim = new TalonFXMechanismSim(motor, mechanism);
    RobotLoop.addPeriodic("TalonFXSim", sim::update);
    return sim;
  }

  /**
   * Declares followers that share the load, all included in the motor model (for example {@code
   * DCMotor.getKrakenX60(2)} with one follower).
   */
  public TalonFXMechanismSim withFollowers(int followers) {
    this.controllerCount = 1 + Math.max(0, followers);
    return this;
  }

  /** The physics behind the motor. */
  public SimMechanism getMechanism() {
    return mechanism;
  }

  /** Advances one robot cycle. Called automatically; tests may call it directly. */
  public void update() {
    double period = CiprixSettings.getLoopPeriodSeconds();
    int steps = Math.max(1, (int) Math.round(period / STEP_SECONDS));
    double dt = period / steps;
    double battery = SimBattery.getVoltage();

    state.setSupplyVoltage(battery);
    double volts = state.getMotorVoltage();
    boolean neutral = !RobotStatus.isEnabled() || (volts == 0.0 && !motor.simBrakeMode());
    double currentLimit = motor.simCurrentLimitAmps() * controllerCount;
    for (int i = 0; i < steps; i++) {
      if (neutral) {
        mechanism.stepNeutral(dt, motor.simBrakeMode());
      } else {
        mechanism.step(volts, dt, currentLimit, battery);
      }
    }

    // Added as a delta, so the zero set by the robot code (setPosition) is kept.
    double rotor = mechanism.getRotorPositionRotations();
    state.addRotorPosition(rotor - lastRotorRotations);
    state.setRotorVelocity(mechanism.getRotorVelocityRps());
    lastRotorRotations = rotor;
  }
}
