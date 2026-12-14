package com.infectedm.tvloja;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageInstaller;
import android.widget.Toast;

public class InstallReceiver extends BroadcastReceiver {
    @Override
    @SuppressWarnings("deprecation")
    public void onReceive(Context ctx, Intent intent) {
        int status = intent.getIntExtra(PackageInstaller.EXTRA_STATUS, PackageInstaller.STATUS_FAILURE);
        if (status == PackageInstaller.STATUS_PENDING_USER_ACTION) {
            Intent confirm = intent.getParcelableExtra(Intent.EXTRA_INTENT);
            if (confirm != null) ctx.startActivity(confirm.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
            return;
        }
        String text = status == PackageInstaller.STATUS_SUCCESS ? "Instalado"
                : "Não instalado: " + intent.getStringExtra(PackageInstaller.EXTRA_STATUS_MESSAGE);
        Toast.makeText(ctx, text, Toast.LENGTH_LONG).show();
        if (status == PackageInstaller.STATUS_SUCCESS && Updates.LAUNCHER.equals(intent.getStringExtra("pkg"))) {
            KeyServices.restore(ctx);
        }
        MainActivity.installed(status == PackageInstaller.STATUS_SUCCESS);
    }
}
