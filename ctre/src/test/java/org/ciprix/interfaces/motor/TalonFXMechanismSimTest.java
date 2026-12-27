package org.ciprix.interfaces.motor;

import static edu.wpi.first.units.Units.Rotations;
import static edu.wpi.first.units.Units.RotationsPerSecond;
import static edu.wpi.first.units.Units.Volts;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.ctre.phoenix6.CANBus;
import com.ctre.phoenix6.unmanaged.Unmanaged;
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

/** A real {@link MotorIOTalonFX} moving a physics model through the Phoenix 6 firmware sim. */
class TalonFXMechanismSimTest {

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

  private static MotorIOInputs run(MotorIOTalonFX motor, TalonFXMechanismSim sim)
      throws InterruptedException {
    MotorIOInputs inputs = new MotorIOInputs();
    // The firmware runs in real time on its own threads.
    for (int i = 0; i < 75; i++) {
      Unmanaged.feedEnable(100);
      sim.update();
      Thread.sleep(20);
    }
    motor.updateInputs(inputs);
    return inputs;
  }

  private static MotorIOTalonFX motor(MotorConfig config) {
    return new MotorIOTalonFX("MechTalon" + nextId, nextId++, new CANBus("rio"), config);
  }

  @Test
  void voltageSpinsTheMechanismInBothInversions() throws InterruptedException {
    for (boolean inverted : new boolean[] {false, true}) {
      MotorConfig config = new MotorConfig();
      config.inverted = inverted;
      config.positionConversionFactor = 1.0 / 3.0;
      MotorIOTalonFX motor = motor(config);
      TalonFXMechanismSim sim =
          TalonFXMechanismSim.attach(
              motor, SimMechanism.roller(DCMotor.getKrakenX60(1), 3.0, 0.001));

      motor.runVoltage(Volts.of(6.0));
      MotorIOInputs inputs = run(motor, sim);

      assertTrue(sim.getMechanism().getVelocityRps() > 10.0, "inverted=" + inverted);
      assertEquals(
          sim.getMechanism().getVelocityRps(), inputs.velocity.in(RotationsPerSecond), 2.0);
      assertTrue(inputs.position.in(Rotations) > 1.0);
    }
  }

  @Test
  void firmwarePositionLoopReachesTheTarget() throws InterruptedException {
    MotorConfig config = new MotorConfig();
    config.brakeMode = true;
    config.positionConversionFactor = 0.1;
    config.kP[0] = 20.0;
    config.kD[0] = 1.0;
    MotorIOTalonFX motor = motor(config);
    TalonFXMechanismSim sim =
        TalonFXMechanismSim.attach(motor, SimMechanism.roller(DCMotor.getKrakenX60(1), 10.0, 0.01));

    motor.runPosition(Rotations.of(1.0));
    MotorIOInputs inputs = run(motor, sim);

    assertEquals(1.0, sim.getMechanism().getPositionRotations(), 0.05);
    assertEquals(1.0, inputs.position.in(Rotations), 0.05);
  }
}
