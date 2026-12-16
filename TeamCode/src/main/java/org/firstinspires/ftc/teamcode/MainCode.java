package org.firstinspires.ftc.teamcode;

import com.qualcomm.robotcore.eventloop.opmode.OpMode;
import com.qualcomm.robotcore.eventloop.opmode.TeleOp;
import com.qualcomm.robotcore.hardware.DcMotor;
import com.qualcomm.robotcore.hardware.DcMotorEx;
import com.qualcomm.robotcore.hardware.DcMotorSimple;
import com.qualcomm.robotcore.hardware.PIDFCoefficients;
import com.qualcomm.robotcore.util.ElapsedTime;

@TeleOp
public class MainCode extends OpMode {
    // מנועים שמחוברים ל-Control Hub (המוח הראשי)
    private DcMotor frr = null; // קדמי ימני - פורט 0
    private DcMotor bkr = null; // אחורי ימני - פורט 1
    private DcMotor picker = null; // מנוע האיסוף (אינטייק) - פורט 2

    // מנועים שמחוברים ל-Expansion Hub (הרחבה)
    private DcMotor frl = null; // קדמי שמאלי - פורט 0
    private DcMotor bkl = null; // אחורי שמאלי - פורט 1
    private DcMotorEx shooter = null; // מנוע היורה (שוטר) - פורט 2

    // נתוני מנוע היורה (goBILDA 5203 ביחס 1:1): 28 פעימות אנקודר לסיבוב מלא, ומקסימום 6000 סיבובים לדקה
    private static final double SHOOTER_TICKS_PER_REV = 28.0;
    private static final double SHOOTER_MAX_RPM = 6000.0;

    // ערכי יעד וכיול שאפשר לשנות תוך כדי נסיעה מהשלט
    private double shooterTargetRpm = 3000.0; // מהירות היעד של השוטר בסיבובים לדקה (RPM)
    private double kP = 40.0; // כמה חזק לתקן שגיאת מהירות
    private double kI = 0.0; // תיקון שגיאה מצטברת (כאן כבוי)
    private double kD = 0.0; // בלימת שינויים חדים (כאן כבוי)
    private double kF = 12.5; // כוח בסיסי לשמירה על המהירות הרצויה

    // בכמה כל לחיצה מקדמת או מנמיכה את הערכים
    private static final double RPM_STEP = 100.0;
    private static final double P_STEP = 1.0;
    private static final double F_STEP = 0.25;
    private static final double TRIGGER_THRESHOLD = 0.2; // מאיזה לחץ הטריגר נחשב "לחוץ"

    // זוכרים מה היה מצב הכפתור בפעם הקודמת כדי שלחיצה אחת לא תקפיץ את המספר עשרות פעמים
    private boolean prevA = false;
    private boolean prevB = false;
    private boolean prevLeftTrigger = false;
    private boolean prevRightTrigger = false;
    private boolean prevX = false;
    private boolean prevStart = false;

    // שעון שמודד כמה זמן עבר מאז שהקוד התחיל
    private ElapsedTime runtime = new ElapsedTime();

    // ממיר מהירות מסיבובים לדקה (RPM) ליחידות שהמנוע מבין (טיקים לשנייה)
    private double rpmToTicksPerSec(double rpm) {
        return (rpm * SHOOTER_TICKS_PER_REV) / 60.0;
    }

    // ממיר מהירות מטיקים לשנייה חזרה ל-RPM כדי שיהיה לנו קל לקרוא במסך
    private double ticksPerSecToRpm(double ticksPerSec) {
        return (ticksPerSec * 60.0) / SHOOTER_TICKS_PER_REV;
    }

    // שולח למנוע השוטר את ערכי ה-PIDF המעודכנים
    private void applyPidCoeffs() {
        shooter.setPIDFCoefficients(
                DcMotor.RunMode.RUN_USING_ENCODER,
                new PIDFCoefficients(kP, kI, kD, kF)
        );
    }

    @Override
    public void init() {
        // מחבר את המשתנים בקוד לשמות שהגדרנו ב-Hardware Map של הטלפון/בקר
        frr = hardwareMap.dcMotor.get("frr");
        frl = hardwareMap.dcMotor.get("frl");
        bkr = hardwareMap.dcMotor.get("bkr");
        picker = hardwareMap.dcMotor.get("picker");
        bkl = hardwareMap.dcMotor.get("bkl");
        shooter = hardwareMap.get(DcMotorEx.class, "shooter");

        runtime.reset(); // מאפס את השעון בתחילת ההפעלה
        telemetry.addData("Init Started, Time: ", "%.2f seconds", runtime.seconds());

        // הופך כיוון לצד שמאל כדי שכשנותנים פקודה קדימה, כל ארבעת הגלגלים יסעו קדימה
        frl.setDirection(DcMotorSimple.Direction.REVERSE);
        bkl.setDirection(DcMotorSimple.Direction.REVERSE);
        frr.setDirection(DcMotorSimple.Direction.FORWARD);
        bkr.setDirection(DcMotorSimple.Direction.FORWARD);

        picker.setDirection(DcMotorSimple.Direction.FORWARD);
        shooter.setDirection(DcMotorSimple.Direction.REVERSE); // הופך כיוון של השוטר לפי הבנייה המכנית

        // גלגלי הנסיעה והאיסוף עוצרים מיד כשאין כוח (BRAKE), והשוטר ממשיך להסתובב חופשי (FLOAT) כשעוזבים
        frl.setZeroPowerBehavior(DcMotor.ZeroPowerBehavior.BRAKE);
        frr.setZeroPowerBehavior(DcMotor.ZeroPowerBehavior.BRAKE);
        bkl.setZeroPowerBehavior(DcMotor.ZeroPowerBehavior.BRAKE);
        bkr.setZeroPowerBehavior(DcMotor.ZeroPowerBehavior.BRAKE);

        picker.setZeroPowerBehavior(DcMotor.ZeroPowerBehavior.BRAKE);
        shooter.setZeroPowerBehavior(DcMotor.ZeroPowerBehavior.FLOAT);

        // מפעיל בקרת מהירות מבוססת אנקודר על השוטר ומכניס את ערכי ה-PIDF ההתחלתיים
        shooter.setMode(DcMotor.RunMode.RUN_USING_ENCODER);
        applyPidCoeffs();
    }

    @Override
    public void loop() {
        telemetry.addData("Loop Started, Time: ", "%.2f seconds", runtime.seconds());

        // קורא את הסטיקים בשלט: y זה קדימה/אחורה (הפוך כי למעלה בסטיק הוא שלילי), x זה שמאלה/ימינה, rx זה סיבוב
        double y = -gamepad1.left_stick_y;
        double x = gamepad1.left_stick_x;
        double rx = gamepad1.right_stick_x;

        // חישוב הכוח הגולמי לכל אחד מ-4 גלגלי המכנום
        double rawFL = y + x + rx;
        double rawBL = y - x + rx;
        double rawFR = y - x - rx;
        double rawBR = y + x - rx;

        // מוודא שאף גלגל לא יקבל ערך גדול מ-1.0, ושומר על היחס בין הגלגלים כשדוחפים את הסטיקים עד הסוף
        double maxMagnitude = Math.max(
                Math.max(Math.abs(rawFL), Math.abs(rawBL)),
                Math.max(Math.abs(rawFR), Math.abs(rawBR))
        );
        double denominator = Math.max(maxMagnitude, 1.0);

        double frontLeftPower  = rawFL / denominator;
        double backLeftPower   = rawBL / denominator;
        double frontRightPower = rawFR / denominator;
        double backRightPower  = rawBR / denominator;

        // מפעיל את האיסוף פנימה או החוצה לפי הכפתורים העליונים (Bumpers), ואם לא לוחצים - עוצר
        if (gamepad1.right_bumper) {
            picker.setPower(1);
        } else if (gamepad1.left_bumper) {
            picker.setPower(-1);
        } else {
            picker.setPower(0);
        }

        // מוריד או מעלה את מהירות היעד של השוטר (RPM) בלחיצה על A או B
        boolean currA = gamepad1.a;
        boolean currB = gamepad1.b;

        if (currA && !prevA) {
            shooterTargetRpm = Math.max(0.0, shooterTargetRpm - RPM_STEP);
        }
        if (currB && !prevB) {
            shooterTargetRpm = Math.min(SHOOTER_MAX_RPM, shooterTargetRpm + RPM_STEP);
        }
        prevA = currA;
        prevB = currB;

        // מוריד או מעלה את P בלחיצה על הטריגרים השמאלי או הימני
        boolean currLeftTrigger = gamepad1.left_trigger > TRIGGER_THRESHOLD;
        boolean currRightTrigger = gamepad1.right_trigger > TRIGGER_THRESHOLD;
        boolean pidChanged = false;

        if (currLeftTrigger && !prevLeftTrigger) {
            kP = Math.max(0.0, kP - P_STEP);
            pidChanged = true;
        }
        if (currRightTrigger && !prevRightTrigger) {
            kP += P_STEP;
            pidChanged = true;
        }
        prevLeftTrigger = currLeftTrigger;
        prevRightTrigger = currRightTrigger;

        // מוריד או מעלה את F בלחיצה על X או Start
        boolean currX = gamepad1.x;
        boolean currStart = gamepad1.start;

        if (currX && !prevX) {
            kF = Math.max(0.0, kF - F_STEP);
            pidChanged = true;
        }
        if (currStart && !prevStart) {
            kF += F_STEP;
            pidChanged = true;
        }
        prevX = currX;
        prevStart = currStart;

        // אם שינינו את P או F, מעדכנים מיד את המנוע
        if (pidChanged) {
            applyPidCoeffs();
        }

        // כל עוד Y לחוץ, השוטר מנסה להגיע למהירות היעד; כשעוזבים, עוצר (0)
        if (gamepad1.y) {
            shooter.setVelocity(rpmToTicksPerSec(shooterTargetRpm));
        } else {
            shooter.setVelocity(0);
        }

        // נסיעה איטית ומדויקת (0.5 כוח) באמצעות חצי הכיוון (D-Pad)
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

        // מציג נתונים בזמן אמת במסך הטלמטריה של הנהג
        double actualTicksPerSec = shooter.getVelocity();
        double actualRpm = ticksPerSecToRpm(actualTicksPerSec);

        telemetry.addData("Shooter Target RPM", "%.0f RPM", shooterTargetRpm);
        telemetry.addData("Shooter Actual RPM", "%.1f RPM", actualRpm);
        telemetry.addData("Shooter Actual Vel", "%.1f ticks/s", actualTicksPerSec);
        telemetry.addData("PIDF Tuning", "P=%.2f | I=%.2f | D=%.2f | F=%.2f", kP, kI, kD, kF);
        telemetry.addData("Controls (RPM / P / F)", "A/B: -/+100 RPM | LT/RT: -/+1 P | X/Start: -/+0.25 F");
        telemetry.addData("Encoder Value", shooter.getCurrentPosition());
        telemetry.addData("Motors", "FL (%.2f), BL (%.2f), FR (%.2f), BR (%.2f)",
                frontLeftPower, backLeftPower, frontRightPower, backRightPower);
        telemetry.update();
    }
}