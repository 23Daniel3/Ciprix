package org.ciprix.util.security;

import edu.wpi.first.wpilibj.DriverStation;
import edu.wpi.first.wpilibj.Timer;
import edu.wpi.first.wpilibj2.command.Command;
import edu.wpi.first.wpilibj2.command.Commands;
import edu.wpi.first.wpilibj2.command.Subsystem;
import edu.wpi.first.wpilibj2.command.button.Trigger;
import java.util.function.BooleanSupplier;
import java.util.function.DoubleConsumer;

/**
 * Detects a motor that is commanded to move but does not (jammed, stalled, or its mechanism is
 * blocked). Detection only changes {@link #getAsBoolean()}; the reaction is up to the robot code,
 * for example {@link #reverseBriefly(DoubleConsumer, Runnable, double, double, Subsystem...)}.
 */
public class LockedMotorDetector implements BooleanSupplier {
  private final double timeThresholdSeconds;
  private final Timer stallTimer;
  private Trigger cachedTrigger;
  private boolean lastValue = false;
  private double minVelocity = Double.POSITIVE_INFINITY;

  public LockedMotorDetector(double timeThresholdSeconds, double minVelocity) {
    this.timeThresholdSeconds = timeThresholdSeconds;
    this.stallTimer = new Timer();
    this.minVelocity = minVelocity;
  }

  public boolean update(boolean shouldBeMoving, double actualVelocity) {
    if (DriverStation.isDisabled()) {
      stallTimer.stop();
      stallTimer.reset();
      lastValue = false;
      return false;
    }

    if (shouldBeMoving && Math.abs(actualVelocity) < Math.abs(minVelocity)) {
      stallTimer.start();
      lastValue = stallTimer.hasElapsed(timeThresholdSeconds);
      return lastValue;
    } else {
      stallTimer.stop();
      stallTimer.reset();
      lastValue = false;
      return false;
    }
  }

  @Override
  public boolean getAsBoolean() {
    return lastValue;
  }

  /**
   * Command that drives the motor at {@code percent} for {@code seconds}, then stops it. Use it to
   * back a jammed mechanism off, with a negative {@code percent} opposite to the direction it was
   * commanded in:
   *
   * <pre>{@code
   * LockedMotorDetector locked = new LockedMotorDetector(0.5, 1.0);
   * locked.asTrigger().onTrue(
   *     LockedMotorDetector.reverseBriefly(motor::runPercentOutput, motor::stop, -0.3, 0.4, intake));
   * }</pre>
   *
   * <p>Bind it with {@code onTrue}, not {@code whileTrue}: the reversal makes the motor move, which
   * clears the lock while the command is still running.
   *
   * <p>Pass the owning subsystem as a requirement, and make sure its {@code periodic()} or state
   * machine does not command the motor while the reversal runs, or the two commands alternate.
   *
   * @param runPercent sends a percent output to the motor, for example {@code
   *     motor::runPercentOutput}
   * @param stop puts the motor in neutral, for example {@code motor::stop}
   * @param percent output while reversing, typically between -1 and 1 and opposite to the jam
   * @param seconds how long to reverse
   * @param requirements subsystems the reversal uses, so it does not collide with other commands
   * @return the command; it ends by itself after {@code seconds}
   */
  public static Command reverseBriefly(
      DoubleConsumer runPercent,
      Runnable stop,
      double percent,
      double seconds,
      Subsystem... requirements) {
    return Commands.startEnd(() -> runPercent.accept(percent), stop::run, requirements)
        .withTimeout(seconds)
        .withName("ReverseBriefly");
  }

  public Trigger asTrigger() {
    if (cachedTrigger == null) {
      cachedTrigger = new Trigger(this);
    }
    return cachedTrigger;
  }
}
