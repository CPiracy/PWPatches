package local.pwrd.pwm.ui

object Forms {

    fun server(switching: Boolean) = form(FormId.SERVER) {
        title("title.selectServer")

        if (switching) {
            close(ActionId.CLOSE)
        }

        content {
            error()
            input(FieldId.SERVER, InputType.URI, "input.serverAddress")
            toggle(FieldId.REMEMBER_SERVER, "toggle.rememberServer")
        }

        actions {
            if (switching) {
                secondary(ActionId.BACK, "button.back")
            }

            primary(ActionId.CONNECT, "button.connect")
        }
    }

    fun trust(switching: Boolean) = form(FormId.TRUST) {
        title("title.trustServer")

        if (switching) {
            close(ActionId.BACK)
        }

        content {
            value(ValueId.SERVER_ADDRESS)
            action(
                FieldId.CURRENT_FINGERPRINT,
                ActionId.SHOW_FINGERPRINT,
                "label.fingerprint",
            )
            label("label.verifyFingerprint")
        }

        actions {
            secondary(ActionId.REJECT_TRUST, "button.rejectTrust")
            primary(ActionId.ACCEPT_TRUST, "button.trust")
        }
    }

    fun retrust(switching: Boolean) = form(FormId.RETRUST) {
        title("title.trustAgain")

        if (switching) {
            close(ActionId.BACK)
        }

        content {
            label("label.fingerprintChanged", TextStyle.WARNING)
            action(
                FieldId.PREVIOUS_FINGERPRINT,
                ActionId.SHOW_FINGERPRINT,
                "label.previousFingerprint",
            )
            action(
                FieldId.CURRENT_FINGERPRINT,
                ActionId.SHOW_FINGERPRINT,
                "label.currentFingerprint",
            )
            label("label.verifyFingerprint")
        }

        actions {
            secondary(ActionId.REJECT_TRUST, "button.rejectTrust")
            primary(ActionId.ACCEPT_TRUST, "button.trustAgain")
        }
    }

    fun fingerprint(switching: Boolean) = form(FormId.FINGERPRINT) {
        title("title.fingerprint")

        if (switching) {
            close(ActionId.BACK)
        }

        content {
            fingerprint()
        }

        actions {
            secondary(ActionId.BACK, "button.back")
            primary(ActionId.COPY_FINGERPRINT, "button.copy")
        }
    }

    fun login(switching: Boolean) = form(FormId.LOGIN) {
        title("title.login")

        if (switching) {
            close(ActionId.CLOSE)
        }

        content {
            error(fallback = ValueId.SERVER_NAME)
            input(FieldId.USERNAME, InputType.TEXT, "input.username")
            input(FieldId.PASSWORD, InputType.PASSWORD, "input.password")
            toggle(FieldId.REMEMBER_LOGIN, "toggle.rememberLogin")
        }

        actions {
            secondary(ActionId.BACK, "button.back")
            primary(ActionId.LOGIN, "button.login")
        }
    }

    fun code(switching: Boolean) = form(FormId.CODE) {
        title("title.code")

        if (switching) {
            close(ActionId.BACK)
        }

        content {
            label("label.enterCode")
            input(FieldId.CODE, InputType.NUMBER, "000000")
            error()
        }

        actions {
            secondary(ActionId.BACK, "button.back")
            primary(ActionId.VERIFY, "button.confirm")
        }
    }

    fun account() = form(FormId.ACCOUNT) {
        title("title.account")
        close(ActionId.CLOSE)

        content {
            value(ValueId.SERVER_NAME)
            value(ValueId.SERVER_ADDRESS)
            value(ValueId.ACCOUNT_LOGIN)
        }

        actions {
            secondary(ActionId.SWITCH_SERVER, "button.switchServer")
            primary(
                ActionId.SWITCH_ACCOUNT,
                "button.switchAccount",
                ButtonStyle.SILVER,
            )
        }
    }
}
