package org.firstinspires.ftc.teamcode;

import com.qualcomm.robotcore.eventloop.opmode.OpMode;
import com.qualcomm.robotcore.eventloop.opmode.TeleOp;
import com.qualcomm.robotcore.hardware.DcMotor;
import com.qualcomm.robotcore.hardware.DcMotorEx;
import com.qualcomm.robotcore.hardware.DcMotorSimple;
import com.qualcomm.robotcore.hardware.Servo;
import com.qualcomm.robotcore.util.ElapsedTime;

@TeleOp
public class MainCode extends OpMode {
    // Declare Control Hub Devices
    private DcMotor frr = null; // 0 on Control Hub
    private DcMotor bkr = null; // 1 on Control Hub
    private DcMotor picker = null; // 2 on Control Hub

    private Servo arm; // 0 on Control Hub

    // Declare Expansion Hub Devices
    private DcMotor frl = null; // 0 on Expansion Hub
    private DcMotor bkl = null; // 1 on Expansion Hub
    private DcMotorEx shooter = null; // 2 on Expansion Hub

    // Target encoder position in ticks (stops once reached)
    private static final int SHOOTER_TARGET_TICKS = 1000;
    private static final double SHOOTER_TICKS = 28;
    private static final double SHOOTER_RUN_POWER = 0.5;

    // Declare Timer
    private ElapsedTime runtime = new ElapsedTime();

    @Override
    public void init() {
        // Initialize Hardware Map
        frr = hardwareMap.dcMotor.get("frr");
        frl = hardwareMap.dcMotor.get("frl");
        bkr = hardwareMap.dcMotor.get("bkr");
        picker = hardwareMap.dcMotor.get("picker");
        bkl = hardwareMap.dcMotor.get("bkl");
        shooter = hardwareMap.get(DcMotorEx.class, "shooter");
        arm = hardwareMap.servo.get("arm");

        runtime.reset(); // reset timer
        telemetry.addData("Init Started, Time: ", "%.2f seconds", runtime.seconds());

        // Set motor directions (reverse one side so all go forward together)
        frl.setDirection(DcMotorSimple.Direction.REVERSE);
        bkl.setDirection(DcMotorSimple.Direction.REVERSE);
        frr.setDirection(DcMotorSimple.Direction.FORWARD);
        bkr.setDirection(DcMotorSimple.Direction.FORWARD);

        picker.setDirection(DcMotorSimple.Direction.FORWARD);
        shooter.setDirection(DcMotorSimple.Direction.REVERSE);

        // Set zero power behavior
        frl.setZeroPowerBehavior(DcMotor.ZeroPowerBehavior.BRAKE);
        frr.setZeroPowerBehavior(DcMotor.ZeroPowerBehavior.BRAKE);
        bkl.setZeroPowerBehavior(DcMotor.ZeroPowerBehavior.BRAKE);
        bkr.setZeroPowerBehavior(DcMotor.ZeroPowerBehavior.BRAKE);

        picker.setZeroPowerBehavior(DcMotor.ZeroPowerBehavior.BRAKE);
        shooter.setZeroPowerBehavior(DcMotor.ZeroPowerBehavior.BRAKE);

        // Encoders: reset to 0, set target position, and switch to RUN_TO_POSITION
        shooter.setMode(DcMotor.RunMode.STOP_AND_RESET_ENCODER);
        shooter.setTargetPosition(SHOOTER_TARGET_TICKS);
        shooter.setMode(DcMotor.RunMode.RUN_TO_POSITION);
    }

    @Override
    public void loop() {
        telemetry.addData("Loop Started, Time: ", "%.2f seconds", runtime.seconds());

        // Read gamepad axes
        double y = -gamepad1.left_stick_y;
        double x = gamepad1.left_stick_x;
        double rx = gamepad1.right_stick_x;

        double denominator = Math.max(Math.abs(y) + Math.abs(x) + Math.abs(rx), 1.0);

        double frontLeftPower  = (y + x + rx) / denominator;
        double backLeftPower   = (y - x + rx) / denominator;
        double frontRightPower = (y - x - rx) / denominator;
        double backRightPower  = (y + x - rx) / denominator;

        frl.setPower(frontLeftPower);
        bkl.setPower(backLeftPower);
        frr.setPower(frontRightPower);
        bkr.setPower(backRightPower);

        if (gamepad1.right_bumper) {
            picker.setPower(1);
        } else if (gamepad1.left_bumper) {
            picker.setPower(-1);
        } else {
            picker.setPower(0);
        }

        // Target-position shooter control: moves to SHOOTER_TARGET_TICKS and stops
        if (gamepad1.start) {
            if (shooter.isBusy() || Math.abs(shooter.getCurrentPosition()) < Math.abs(SHOOTER_TARGET_TICKS)) {
                shooter.setPower(SHOOTER_RUN_POWER);
            } else {
                shooter.setPower(0.0);
            }
        } else {
            shooter.setPower(0.0);
        }

        if (gamepad1.b) {
            // Reserved as in original structure
        }

        if (gamepad1.a) {
            // Reserved as in original structure
        }

        // Driving Controls using D-Pad
        if (gamepad1.dpad_up) {
            frl.setPower(0.5);
            bkl.setPower(0.5);
            frr.setPower(0.5);
            bkr.setPower(0.5);
        }
        if (gamepad1.dpad_down) {
            frl.setPower(-0.5);
            bkl.setPower(-0.5);
            frr.setPower(-0.5);
            bkr.setPower(-0.5);
        }
        if (gamepad1.dpad_left) {
            frl.setPower(-0.5);
            bkl.setPower(0.5);
            frr.setPower(0.5);
            bkr.setPower(-0.5);
        }
        if (gamepad1.dpad_right) {
            frl.setPower(0.5);
            bkl.setPower(-0.5);
            frr.setPower(-0.5);
            bkr.setPower(0.5);
        }

        if (gamepad1.y) {
            arm.setPosition(0.4);
        } else {
            arm.setPosition(0.5);
        }

        // Feedback
        telemetry.addData("Shooter Target Ticks", SHOOTER_TARGET_TICKS);
        telemetry.addData("Shooter Actual Vel", "%.1f ticks/s", shooter.getVelocity());
        telemetry.addData("Encoder Value: ", shooter.getCurrentPosition());
        telemetry.addData("Shooter Busy", shooter.isBusy());
        telemetry.addData("Motors", "FL (%.2f), BL (%.2f), FR (%.2f), BR (%.2f)",
                frontLeftPower, backLeftPower, frontRightPower, backRightPower);
        telemetry.update();
    }
}