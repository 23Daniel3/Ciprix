package org.ciprix.interfaces.motor;

import com.revrobotics.sim.SparkFlexSim;
import com.revrobotics.sim.SparkMaxSim;
import com.revrobotics.spark.SparkFlex;
import com.revrobotics.spark.SparkMax;
import com.revrobotics.spark.SparkSim;
import org.ciprix.CiprixSettings;
import org.ciprix.interfaces.motor.advanced.MotorConfig;
import org.ciprix.interfaces.motor.advanced.MotorConfig.FeedbackSensorType;
import org.ciprix.sim.SimBattery;
import org.ciprix.sim.SimMechanism;
import org.ciprix.util.RobotLoop;
import org.ciprix.util.RobotStatus;

/**
 * Connects a real {@link MotorIOSparkMax} or {@link MotorIOSparkFlex} to a physics model, so the
 * REVLib simulated SPARK (PID, feedforward, MAXMotion) drives the mechanism. Only call it in
 * simulation:
 *
 * <pre>{@code
 * SparkMechanismSim.attach(
 *     motor, SimMechanism.flywheel(DCMotor.getNeoVortex(1), 1.0, 0.004));
 * }</pre>
 *
 * <p>It advances once per robot cycle by itself. The primary encoder reads the rotor; an alternate,
 * external or absolute encoder is taken to be mounted on the output of the mechanism.
 */
public final class SparkMechanismSim {

  private static final double STEP_SECONDS = 0.001;

  /** Position and velocity of the simulated sensor that closes the loop. */
  private interface Sensor {
    double getPosition();

    void set(double position, double velocity);
  }

  private final MotorIOSparkBase motor;
  private final SimMechanism mechanism;
  private final SparkSim spark;
  private final Sensor sensor;
  private final boolean onMechanism;
  private final boolean absolute;
  private final double positionFactor;
  private final double velocityFactor;
  private double lastRotations;
  private int controllerCount = 1;

  private SparkMechanismSim(MotorIOSparkBase motor, SimMechanism mechanism) {
    this.motor = motor;
    this.mechanism = mechanism;
    this.spark = new SparkSim(motor.motor, mechanism.getMotor());

    MotorConfig config = motor.simConfig();
    FeedbackSensorType type = motor.simSensorType();
    this.absolute = type == FeedbackSensorType.ABSOLUTE_DATAPORT;
    this.onMechanism = absolute || type == FeedbackSensorType.ALTERNATE;
    this.positionFactor = factor(config.positionConversionFactor);
    this.velocityFactor = factor(config.velocityConversionFactor);
    this.sensor = sensorFor(type);
    this.lastRotations = sensorRotations();
    if (absolute) {
      sensor.set(lastRotations * positionFactor, 0.0);
    }
    spark.setBusVoltage(SimBattery.getVoltage());
    SimBattery.addLoad(() -> mechanism.getSupplyCurrentAmps(SimBattery.getVoltage()));
  }

  /** Simulates {@code motor} driving {@code mechanism}, updated every robot cycle. */
  public static SparkMechanismSim attach(MotorIOSparkBase motor, SimMechanism mechanism) {
    SparkMechanismSim sim = new SparkMechanismSim(motor, mechanism);
    RobotLoop.addPeriodic("SparkSim", sim::update);
    return sim;
  }

  /**
   * Declares followers that share the load, all included in the motor model (for example {@code
   * DCMotor.getNeoVortex(2)} with one follower).
   */
  public SparkMechanismSim withFollowers(int followers) {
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
    double currentLimit = motor.simCurrentLimitAmps() * controllerCount;
    boolean brake = motor.simBrakeMode();

    for (int i = 0; i < steps; i++) {
      // The SPARK closes its loop on the present sensor values, like the real one at 1 kHz.
      double position = sensor.getPosition();
      spark.setPosition(position);
      spark.iterate(sensorRps() * 60.0 * velocityFactor, battery, dt);

      double volts = spark.getAppliedOutput() * battery;
      if (!RobotStatus.isEnabled() || (volts == 0.0 && !brake)) {
        mechanism.stepNeutral(dt, brake);
      } else {
        mechanism.step(volts, dt, currentLimit, battery);
      }

      double rotations = sensorRotations();
      // Relative sensors move by a delta, so the zero set by the robot code is kept.
      double next =
          absolute
              ? rotations * positionFactor
              : position + (rotations - lastRotations) * positionFactor;
      lastRotations = rotations;
      double velocity = sensorRps() * 60.0 * velocityFactor;
      spark.setPosition(next);
      spark.setVelocity(velocity);
      sensor.set(next, velocity);
      spark.setMotorCurrent(Math.abs(mechanism.getCurrentAmps()) / controllerCount);
    }
  }

  private static double factor(double configured) {
    return configured != 0.0 ? configured : 1.0;
  }

  private double sensorRotations() {
    return onMechanism ? mechanism.getPositionRotations() : mechanism.getRotorPositionRotations();
  }

  private double sensorRps() {
    return onMechanism ? mechanism.getVelocityRps() : mechanism.getRotorVelocityRps();
  }

  private Sensor sensorFor(FeedbackSensorType type) {
    switch (type) {
      case ABSOLUTE_DATAPORT -> {
        var encoder = spark.getAbsoluteEncoderSim();
        return sensor(encoder::getPosition, encoder::setPosition, encoder::setVelocity);
      }
      case ALTERNATE -> {
        if (motor.motor instanceof SparkMax max) {
          var encoder = new SparkMaxSim(max, mechanism.getMotor()).getAlternateEncoderSim();
          return sensor(encoder::getPosition, encoder::setPosition, encoder::setVelocity);
        }
        var encoder =
            new SparkFlexSim((SparkFlex) motor.motor, mechanism.getMotor()).getExternalEncoderSim();
        return sensor(encoder::getPosition, encoder::setPosition, encoder::setVelocity);
      }
      default -> {
        var encoder = spark.getRelativeEncoderSim();
        return sensor(encoder::getPosition, encoder::setPosition, encoder::setVelocity);
      }
    }
  }

  private static Sensor sensor(
      java.util.function.DoubleSupplier position,
      java.util.function.DoubleConsumer setPosition,
      java.util.function.DoubleConsumer setVelocity) {
    return new Sensor() {
      @Override
      public double getPosition() {
        return position.getAsDouble();
      }

      @Override
      public void set(double newPosition, double velocity) {
        setPosition.accept(newPosition);
        setVelocity.accept(velocity);
      }
    };
  }
}
