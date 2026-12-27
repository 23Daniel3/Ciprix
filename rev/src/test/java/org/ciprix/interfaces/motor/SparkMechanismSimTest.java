package org.ciprix.interfaces.motor;

import static edu.wpi.first.units.Units.Rotations;
import static edu.wpi.first.units.Units.RotationsPerSecond;
import static edu.wpi.first.units.Units.Volts;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import edu.wpi.first.hal.HAL;
import edu.wpi.first.math.system.plant.DCMotor;
import edu.wpi.first.wpilibj.simulation.DriverStationSim;
import org.ciprix.interfaces.motor.advanced.MotorConfig;
import org.ciprix.interfaces.motor.advanced.MotorIO.MotorIOInputs;
import org.ciprix.sim.SimMechanism;
import org.ciprix.util.RobotLoop;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/** Real SPARK MotorIOs moving a physics model through the REVLib simulated controller. */
class SparkMechanismSimTest {

  private static int nextId = 50;

  @BeforeAll
  static void enable() {
    HAL.initialize(500, 0);
    RobotLoop.setAutoStart(false);
    DriverStationSim.setDsAttached(true);
    DriverStationSim.setEnabled(true);
    DriverStationSim.notifyNewData();
  }

  @AfterAll
  static void disable() {
    DriverStationSim.setEnabled(false);
    DriverStationSim.notifyNewData();
    RobotLoop.clearForTesting();
    RobotLoop.setAutoStart(true);
  }

  private static MotorIOInputs run(MotorIOSparkBase motor, SparkMechanismSim sim) {
    for (int i = 0; i < 100; i++) {
      sim.update();
    }
    MotorIOInputs inputs = new MotorIOInputs();
    motor.updateInputs(inputs);
    return inputs;
  }

  @Test
  void voltageSpinsTheMechanism() {
    MotorConfig config = new MotorConfig();
    config.inverted = true;
    MotorIOSparkFlex motor = new MotorIOSparkFlex("MechFlex", nextId++, config);
    SparkMechanismSim sim =
        SparkMechanismSim.attach(motor, SimMechanism.flywheel(DCMotor.getNeoVortex(1), 1.0, 0.004));

    motor.runVoltage(Volts.of(6.0));
    MotorIOInputs inputs = run(motor, sim);

    double rps = sim.getMechanism().getVelocityRps();
    assertTrue(rps > 20.0, "rps " + rps);
    assertEquals(rps, inputs.velocity.in(RotationsPerSecond), 0.05 * rps);
    assertTrue(inputs.position.in(Rotations) > 10.0);
  }

  @Test
  void controllerPositionLoopReachesTheTarget() {
    MotorConfig config = new MotorConfig();
    config.brakeMode = true;
    config.positionConversionFactor = 0.1;
    config.velocityConversionFactor = 0.1;
    config.kP[0] = 0.5;
    MotorIOSparkMax motor = new MotorIOSparkMax("MechMax", nextId++, config);
    SparkMechanismSim sim =
        SparkMechanismSim.attach(motor, SimMechanism.roller(DCMotor.getNEO(1), 10.0, 0.01));

    motor.runPosition(Rotations.of(1.0));
    MotorIOInputs inputs = run(motor, sim);

    assertEquals(1.0, sim.getMechanism().getPositionRotations(), 0.05);
    assertEquals(1.0, inputs.position.in(Rotations), 0.05);
  }
}
