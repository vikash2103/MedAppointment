package com.app1.makemedicalappointment;

import android.content.Context;
import android.content.Intent;

public final class NavUtil {
    private NavUtil(){}

    public static void goToWelcomeClearingBackstack(Context c) {
        Intent i = new Intent(c, WelcomeActivity.class);
        i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
        c.startActivity(i);
    }
}
