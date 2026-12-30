package com.spline7.chainlink;

import android.app.admin.DeviceAdminReceiver;
import android.app.admin.DevicePolicyManager;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;

/** Android won't uninstall an active device admin. That is the only thing this is used for. */
public class Admin extends DeviceAdminReceiver {
    static ComponentName name(Context c) { return new ComponentName(c, Admin.class); }
    private static DevicePolicyManager manager(Context c) {
        return (DevicePolicyManager) c.getSystemService(Context.DEVICE_POLICY_SERVICE);
    }
    static boolean on(Context c) { return manager(c).isAdminActive(name(c)); }
    static void turnOff(Context c) { if (on(c)) manager(c).removeActiveAdmin(name(c)); }

    @Override public CharSequence onDisableRequested(Context c, Intent i) {
        return new Store(c).linked()
                ? "Your phone is linked. Turning this off lets Chainlink be uninstalled without your Brick."
                : "Chainlink can't link your phone until you turn this back on.";
    }
}
