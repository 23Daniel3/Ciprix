package org.ciprix.util;

import static edu.wpi.first.util.ErrorMessages.requireNonNullParam;

import edu.wpi.first.wpilibj2.command.Command;
import edu.wpi.first.wpilibj2.command.Commands;
import edu.wpi.first.wpilibj2.command.Subsystem;
import java.util.HashSet;
import java.util.Set;
import java.util.concurrent.atomic.AtomicBoolean;

/** Small helpers that build on {@link Command} composition. */
public final class CommandUtils {

  private CommandUtils() {}

  /**
   * Runs {@code command}, but gives up after {@code seconds}: the command is interrupted and {@code
   * onTimeout} runs in its place. If {@code command} finishes on its own first, {@code onTimeout}
   * does not run.
   *
   * <p>If the returned command is cancelled from outside (for example by a button or another
   * command requiring the same subsystem), neither {@code command} nor {@code onTimeout} is started
   * again; the safety action only runs when the time limit is what ended the command.
   *
   * <p>The returned command requires the subsystems of both {@code command} and {@code onTimeout}.
   * A new timer starts every time the returned command is scheduled.
   *
   * @param command the command to run with a time limit
   * @param seconds time limit in seconds, measured from when the returned command starts
   * @param onTimeout safety command or action to run if the time limit is reached
   * @return the composed command
   */
  public static Command withTimeoutThen(Command command, double seconds, Command onTimeout) {
    requireNonNullParam(command, "command", "withTimeoutThen");
    requireNonNullParam(onTimeout, "onTimeout", "withTimeoutThen");
    if (!(seconds >= 0.0)) {
      throw new IllegalArgumentException("withTimeoutThen: seconds must be >= 0, got " + seconds);
    }

    Set<Subsystem> requirements = new HashSet<>(command.getRequirements());
    requirements.addAll(onTimeout.getRequirements());

    return Commands.defer(
            () -> {
              AtomicBoolean timedOut = new AtomicBoolean(false);
              Command clock =
                  Commands.waitSeconds(seconds).andThen(Commands.runOnce(() -> timedOut.set(true)));
              return Commands.race(command, clock)
                  .andThen(Commands.either(onTimeout, Commands.none(), timedOut::get));
            },
            requirements)
        .withName("withTimeoutThen(" + command.getName() + ", " + seconds + " s)");
  }
}
