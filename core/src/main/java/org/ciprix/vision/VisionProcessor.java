package org.ciprix.vision;

import edu.wpi.first.math.Matrix;
import edu.wpi.first.math.geometry.Pose2d;
import edu.wpi.first.math.geometry.Pose3d;
import edu.wpi.first.math.numbers.N1;
import edu.wpi.first.math.numbers.N3;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.ciprix.util.RobotClock;
import org.ciprix.vision.VisionFilter.Rejection;
import org.littletonrobotics.junction.Logger;

/**
 * The part of the vision that decides, with no hardware: it takes what each camera saw, throws away
 * the bad poses and the images already used, and sends the good ones to the pose estimator with
 * their standard deviations. {@link AprilTagVision} uses it; a team with its own vision subsystem
 * can use it directly.
 *
 * <p>Each image is judged once: an image that comes again (a camera read as "latest value" in every
 * cycle) is a {@link Rejection#DUPLICATE}, so it never counts twice in the pose estimator.
 */
public final class VisionProcessor {

  /** Receives the accepted poses, usually {@code drivetrain::addVisionMeasurement}. */
  @FunctionalInterface
  public interface MeasurementConsumer {
    void accept(Pose2d pose, double timestampSeconds, Matrix<N3, N1> standardDeviations);
  }

  /** How long after an accepted pose the estimate counts as trusted (see VisionFilter.maxJump). */
  public static final double TRUST_SECONDS = 1.0;

  private static final Pose3d[] NO_POSES = new Pose3d[0];

  private final MeasurementConsumer consumer;
  private VisionFilter filter;
  private VisionStdDevs stdDevs;
  private final Map<String, Camera> cameras = new HashMap<>();
  private double lastAcceptedTime = Double.NEGATIVE_INFINITY;

  /** State and log keys of one camera, built once so the loop does not concatenate strings. */
  private static final class Camera {
    final double[] lastTimestamps = new double[PoseObservation.Type.values().length];
    int acceptedTotal;
    int rejectedTotal;
    final String acceptedPosesKey;
    final String rejectedPosesKey;
    final String acceptedCountKey;
    final String rejectedCountKey;
    final String lastRejectionKey;

    Camera(String name) {
      Arrays.fill(lastTimestamps, Double.NEGATIVE_INFINITY);
      String prefix = "Vision/" + name + "/";
      acceptedPosesKey = prefix + "AcceptedPoses";
      rejectedPosesKey = prefix + "RejectedPoses";
      acceptedCountKey = prefix + "AcceptedCount";
      rejectedCountKey = prefix + "RejectedCount";
      lastRejectionKey = prefix + "LastRejection";
    }
  }

  /**
   * @param filter rules that decide which poses are used
   * @param stdDevs how much each pose is trusted
   * @param consumer receives the accepted poses
   */
  public VisionProcessor(VisionFilter filter, VisionStdDevs stdDevs, MeasurementConsumer consumer) {
    this.filter = filter == null ? new VisionFilter() : filter;
    this.stdDevs = stdDevs == null ? new VisionStdDevs() : stdDevs;
    this.consumer = consumer == null ? (pose, timestamp, deviations) -> {} : consumer;
  }

  /** Replaces the rules. */
  public void setFilter(VisionFilter filter) {
    if (filter != null) {
      this.filter = filter;
    }
  }

  /** Replaces the standard deviations. */
  public void setStdDevs(VisionStdDevs stdDevs) {
    if (stdDevs != null) {
      this.stdDevs = stdDevs;
    }
  }

  /** The rules in use. */
  public VisionFilter getFilter() {
    return filter;
  }

  /**
   * Uses what one camera saw in this cycle: the good poses go to the pose estimator, oldest first.
   *
   * @param camera name of the camera, used in the log keys ({@code Vision/<camera>/...})
   * @param inputs what the camera saw
   * @param cameraFactor 1 for a normal camera, more for a camera trusted less
   * @param yawRateRadPerSec how fast the robot turns
   * @param robotSpeed speed of the robot in m/s, for {@link VisionStdDevs#motionPenalty}
   * @param estimatedPose where the pose estimator thinks the robot is (may be null)
   * @return how many poses were accepted
   */
  public int process(
      String camera,
      VisionIO.VisionIOInputs inputs,
      double cameraFactor,
      double yawRateRadPerSec,
      double robotSpeed,
      Pose2d estimatedPose) {
    double now = RobotClock.now();
    Camera state = cameras.get(camera);
    if (state == null) {
      state = new Camera(camera);
      cameras.put(camera, state);
    }
    VisionFilter.Context context =
        new VisionFilter.Context(yawRateRadPerSec, estimatedPose, hasRecentPose(now));
    List<Pose3d> accepted = new ArrayList<>();
    List<Pose3d> rejected = new ArrayList<>();
    Rejection lastRejection = Rejection.NONE;

    for (PoseObservation observation : inputs.poseObservations) {
      if (observation == null) {
        continue;
      }
      int type = observation.type().ordinal();
      double last = state.lastTimestamps[type];
      Rejection rejection =
          observation.timestamp() <= last
              ? Rejection.DUPLICATE
              : filter.check(observation, context);
      if (rejection != Rejection.DUPLICATE) {
        state.lastTimestamps[type] = observation.timestamp();
      }
      if (rejection == Rejection.NONE) {
        lastAcceptedTime = now;
        consumer.accept(
            observation.toPose2d(),
            observation.timestamp(),
            stdDevs.compute(observation, cameraFactor, robotSpeed));
        accepted.add(observation.pose());
      } else {
        lastRejection = rejection;
        if (observation.pose() != null) {
          rejected.add(observation.pose());
        }
      }
    }

    state.acceptedTotal += accepted.size();
    state.rejectedTotal += rejected.size();
    Logger.recordOutput(state.acceptedPosesKey, accepted.toArray(NO_POSES));
    Logger.recordOutput(state.rejectedPosesKey, rejected.toArray(NO_POSES));
    Logger.recordOutput(state.acceptedCountKey, state.acceptedTotal);
    Logger.recordOutput(state.rejectedCountKey, state.rejectedTotal);
    if (lastRejection != Rejection.NONE) {
      Logger.recordOutput(state.lastRejectionKey, lastRejection.name());
    }
    return accepted.size();
  }

  /** True when a pose was accepted in the last {@value #TRUST_SECONDS} s. */
  public boolean hasRecentPose() {
    return hasRecentPose(RobotClock.now());
  }

  private boolean hasRecentPose(double now) {
    return now - lastAcceptedTime < TRUST_SECONDS;
  }

  /** Time of the last accepted pose on the robot clock (negative infinity when none yet). */
  public double getLastAcceptedTime() {
    return lastAcceptedTime;
  }
}
