---
sidebar_position: 100
---

# Release notes

Versions follow `<season>.<minor>.<patch>`. Every release is on
[GitHub](https://github.com/23Daniel3/Ciprix/releases), where the full changelog lives.

## Unreleased

- `VirtualSubsystem`: a periodic base class with no scheduler requirements, registered with `RobotLoop`.
- `CommandUtils.withTimeoutThen(command, seconds, onTimeout)`: a time limit for any command that runs a safety action when it is hit.
- `BasicMotorBase.setOutputRange(min, max)`: changes the output range at runtime. Percent requests are remapped into the range.
- `LockedMotorDetector.reverseBriefly(...)`: a command that reverses a locked motor for a set time.
- `templates/skeleton/advantagescope/`: an AdvantageScope robot folder with `config.json` and a README (no `model.glb` yet).
- Vendor firmware simulation: `TalonFXMechanismSim.attach` and `SparkMechanismSim.attach` drive the real TalonFX and SPARK objects in simulation.
- Fixes: the Limelight reads every image and follows the heartbeat; the log start time is recorded as `BootTime` (was `BuildTime`); fewer allocations in the loop.

## 2026.3.0

The final Ciprix release for the 2026 season. Setup is simpler: one vendordep and one base class.
It also adds more than 40 test classes and fixes the bugs those tests found.

### Highlights

- **`CiprixRobot`.** `Robot` extends `CiprixRobot` instead of `LoggedRobot`. It sets up AdvantageKit
  logging, the runtime and tuning modes, `AutoLogOutputManager`, the default pre-match checklist
  and the command scheduler. See [Getting started](getting-started.md).
- **One vendordep.** `Ciprix.json` bundles every module and `commons-math3`.
- **New guides:** [Controllers](controllers.md), [Zones](zones.md),
  [Driving helpers](driving-helpers.md), [Safety](safety.md) and
  [Tunables and dashboard](tunables-and-dashboard.md).
- **Runnable examples** under `examples/`: `arm-elevator`, `rev-and-phoenix5`, `swerve-vision` and
  `power-and-pit`. Each is a complete robot project built in CI against the library.

### Migrating from 2026.2.x

1. **Vendordeps.** Update `Ciprix.json`, then **delete** `vendordeps/Ciprix-CTRE.json`,
   `Ciprix-REV.json`, `Ciprix-Phoenix5.json` and `Ciprix-PathPlanner.json`. You can also remove
   the `commons-math3` line from `build.gradle`.
2. **Robot.java.** Extend `CiprixRobot`: call `super(Constants.simMode, Constants.tuningMode)`,
   move the `CiprixSettings.set...` calls into `configure()`, return your auto from
   `getAutonomousCommand()`, and remove your own Logger setup and scheduler calls. Use
   `CiprixSettings.Mode` instead of your own `Mode` enum. `LoggedRobot` still works if you are
   not ready to switch.
3. **Behavior changes. Retest these on the robot:**
   - `ShotOnTheMoveCalculator`: the sign of the lateral compensation angle is fixed. Remove any
     workaround that flipped it.
   - `AntiTipping` / `AntiTippingAccel`: the correction is now robot-relative (+pitch drives +X,
     +roll drives −Y).
   - `TargetAssistModifier`, `ZoneRepulsionModifier`, `DualZoneSuctionBumpModifier`: they now
     convert field directions to the driver frame. Before, they pushed the wrong way on Red.
   - `AllianceSelector.isRed()` / `isBlue()` use the resolved alliance, matching
     `AllianceFlipUtil`.
   - `PIDRotation`: the output is limited to the drivetrain's max angular speed.

### Fixes

- `TunableControls`: the copy constructor keeps the profiled flag, plain controllers apply the
  period, velocity tolerance and continuous input, and tunable controllers read their gains as
  soon as they are created.
- `AntiTippingAccel` reads the nominal limits once and restores them correctly; `reset()` clears
  all state; new `getLastState()` for logging.
- `SuperStructureBase` rejects a null initial request before the subsystem is registered.
- CTRE: `EncoderIOCANcoder` retries its boot configuration (up to 5 attempts) and reports an error
  when the device never answers; `setPosition` now accounts for the software offset and position
  conversion factor; `TalonConfigs` warns when a CANcoder with a software offset is used as Talon
  hardware feedback.
- REV: SPARKs no longer print the REVLib "kG is overriden by kCos" warning on every boot.

### Additions

- `TranslationModifier.fieldToDriver(...)` for custom modifiers.
- `EncoderIOCANcoder(name, id, CANBus, config)` and `getCANcoder()`.
- `MotorIOTalonSRX.getTalon()` and `MotorIOVictorSPX.getVictor()`.
- `PreMatchChecklist.addDefaults()` can be called more than once safely.

### Tests

Pure-logic tests (filters, zones, slew limiters, detectors, alliance flip, drivetrain assists,
anti-tipping, encoders, SuperStructure, motors, tunables, shot calculator, controllers) and
hardware tests on the vendor simulators (Phoenix 6, REVLib, Phoenix 5 and every PWM motor type).

## 2026.2.1 (unreleased, included in 2026.3.0)

Internal documentation milestone (not tagged as a standalone GitHub release; included in 2026.3.0):
all guides and code comments were translated to English.

## 2026.2.0

First release of Ciprix as a library, published as a vendordep: the core, CTRE, REV, Phoenix 5,
PathPlanner and annotation-processor modules, with a Maven repository and `Ciprix*.json` files on
GitHub Pages, plus the robot template in `templates/skeleton`.
