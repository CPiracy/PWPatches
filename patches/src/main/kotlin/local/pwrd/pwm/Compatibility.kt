package local.pwrd.pwm

import app.morphe.patcher.patch.ApkFileType
import app.morphe.patcher.patch.Compatibility

val COMPATIBILITY_PWM = Compatibility(
    name = "Perfect World Mobile",
    packageName = "com.pwrd.pwm",
    apkFileType = ApkFileType.XAPK_REQUIRED,
)
