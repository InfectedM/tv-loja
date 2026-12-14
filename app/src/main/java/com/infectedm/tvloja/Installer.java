package com.infectedm.tvloja;

import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageInfo;
import android.content.pm.PackageInstaller;
import android.content.pm.PackageManager;
import android.content.pm.Signature;

import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.Arrays;

final class Installer {
    static void install(Context ctx, File apk, String expectedPackage) throws IOException {
        requireSameSigner(ctx, apk, expectedPackage);
        PackageInstaller installer = ctx.getPackageManager().getPackageInstaller();
        int id = installer.createSession(
                new PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL));
        try (PackageInstaller.Session session = installer.openSession(id)) {
            try (InputStream in = new FileInputStream(apk);
                 OutputStream out = session.openWrite("apk", 0, apk.length())) {
                Net.copy(in, out);
                session.fsync(out);
            }
            Intent status = new Intent(ctx, InstallReceiver.class).putExtra("pkg", expectedPackage);
            // Mutable: the system fills in the result and the confirmation screen to show.
            int flags = PendingIntent.FLAG_UPDATE_CURRENT
                    | (android.os.Build.VERSION.SDK_INT >= 31 ? PendingIntent.FLAG_MUTABLE : 0);
            session.commit(PendingIntent.getBroadcast(ctx, id, status, flags).getIntentSender());
        }
    }

    /** Only APKs signed with the store's own key, and only under the package the catalog names. */
    @SuppressWarnings("deprecation")
    private static void requireSameSigner(Context ctx, File apk, String expectedPackage) throws IOException {
        PackageManager pm = ctx.getPackageManager();
        PackageInfo theirs = pm.getPackageArchiveInfo(apk.getPath(), PackageManager.GET_SIGNATURES);
        Signature[] mine;
        try {
            mine = pm.getPackageInfo(ctx.getPackageName(), PackageManager.GET_SIGNATURES).signatures;
        } catch (PackageManager.NameNotFoundException e) {
            throw new IOException(e);
        }
        if (theirs == null || !theirs.packageName.equals(expectedPackage)
                || theirs.signatures == null || !Arrays.equals(mine, theirs.signatures)) {
            throw new IOException("a assinatura da app não é a esperada");
        }
    }
}
