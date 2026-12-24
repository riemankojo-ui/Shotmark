package com.samarid.shotmark;

import android.app.ActivityManager;
import android.content.ContentResolver;
import android.content.Context;
import android.content.ContentValues;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.net.Uri;
import android.os.Build;
import android.os.Environment;
import android.provider.MediaStore;
import android.provider.Settings;
import android.util.Base64;

import com.getcapacitor.JSObject;
import com.getcapacitor.Plugin;
import com.getcapacitor.PluginCall;
import com.getcapacitor.PluginMethod;
import com.getcapacitor.annotation.CapacitorPlugin;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.OutputStream;
import java.util.List;

@CapacitorPlugin(name = "Shot")
public class ShotPlugin extends Plugin {

    /** Returns the screenshot captured by the assistant (base64 PNG), once. */
    @PluginMethod
    public void getPending(PluginCall call) {
        JSObject ret = new JSObject();
        Intent in = getActivity().getIntent();
        String path = in == null ? null : in.getStringExtra("shot");
        if (path == null) {
            Uri u = null;
            String act = in == null ? null : in.getAction();
            if (Intent.ACTION_EDIT.equals(act)) u = in.getData();
            else if (Intent.ACTION_SEND.equals(act)) u = in.getParcelableExtra(Intent.EXTRA_STREAM);
            if (u == null) { call.resolve(ret); return; }
            in.setAction(Intent.ACTION_MAIN);
            in.setData(null);
            in.removeExtra(Intent.EXTRA_STREAM);
            try {
                java.io.InputStream is = getContext().getContentResolver().openInputStream(u);
                ByteArrayOutputStream bos = new ByteArrayOutputStream();
                byte[] buf = new byte[65536];
                int n;
                while ((n = is.read(buf)) > 0) bos.write(buf, 0, n);
                is.close();
                ret.put("data", Base64.encodeToString(bos.toByteArray(), Base64.NO_WRAP));
                call.resolve(ret);
            } catch (Exception e) {
                call.reject("Could not read image: " + e.getMessage());
            }
            return;
        }
        in.removeExtra("shot");
        try {
            File f = new File(path);
            FileInputStream fis = new FileInputStream(f);
            ByteArrayOutputStream bos = new ByteArrayOutputStream();
            byte[] buf = new byte[65536];
            int n;
            while ((n = fis.read(buf)) > 0) bos.write(buf, 0, n);
            fis.close();
            f.delete();
            ret.put("data", Base64.encodeToString(bos.toByteArray(), Base64.NO_WRAP));
            call.resolve(ret);
        } catch (Exception e) {
            call.reject("Could not read screenshot: " + e.getMessage());
        }
    }

    /** Saves a base64 PNG to Pictures/ShotMark. */
    @PluginMethod
    public void save(PluginCall call) {
        String data = call.getString("data");
        if (data == null) { call.reject("No data"); return; }
        try {
            byte[] bytes = Base64.decode(data, Base64.DEFAULT);
            ContentResolver r = getContext().getContentResolver();
            ContentValues v = new ContentValues();
            v.put(MediaStore.Images.Media.DISPLAY_NAME, "ShotMark_" + System.currentTimeMillis() + ".png");
            v.put(MediaStore.Images.Media.MIME_TYPE, "image/png");
            v.put(MediaStore.Images.Media.RELATIVE_PATH, Environment.DIRECTORY_PICTURES + "/ShotMark");
            v.put(MediaStore.Images.Media.IS_PENDING, 1);
            Uri uri = r.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, v);
            if (uri == null) { call.reject("Could not create file"); return; }
            OutputStream os = r.openOutputStream(uri);
            os.write(bytes);
            os.close();
            v.clear();
            v.put(MediaStore.Images.Media.IS_PENDING, 0);
            r.update(uri, v, null, null);
            call.resolve();
        } catch (Exception e) {
            call.reject("Save failed: " + e.getMessage());
        }
    }

    /** Sends the app to the background (back to whatever you were doing). */
    @PluginMethod
    public void done(PluginCall call) {
        getActivity().moveTaskToBack(true);
        call.resolve();
    }

    /** Opens the system screen where you pick the default digital assistant. */
    @PluginMethod
    public void openSettings(PluginCall call) {
        Intent i = new Intent(Settings.ACTION_VOICE_INPUT_SETTINGS);
        i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        getActivity().startActivity(i);
        call.resolve();
    }

    /** Opens Accessibility settings, where the floating button is switched on. */
    @PluginMethod
    public void openButtonSettings(PluginCall call) {
        Intent i = new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS);
        i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        getActivity().startActivity(i);
        call.resolve();
    }

    /** Reports whether Android sees ShotMark as an assistant, for troubleshooting. */
    @PluginMethod
    public void diagnose(PluginCall call) {
        JSObject r = new JSObject();
        try {
            Context c = getContext();
            PackageManager pm = c.getPackageManager();
            r.put("android", Build.VERSION.RELEASE + " (API " + Build.VERSION.SDK_INT + ")");
            ActivityManager am = (ActivityManager) c.getSystemService(Context.ACTIVITY_SERVICE);
            r.put("lowRamDevice", am.isLowRamDevice());
            String cur = Settings.Secure.getString(c.getContentResolver(), "assistant");
            r.put("currentAssistant", cur == null || cur.isEmpty() ? "none" : cur);
            List<ResolveInfo> l = pm.queryIntentServices(
                new Intent("android.service.voice.VoiceInteractionService"), PackageManager.GET_META_DATA);
            boolean found = false, meta = false;
            String perm = "";
            for (ResolveInfo ri : l) {
                if (ri.serviceInfo.packageName.equals(c.getPackageName())) {
                    found = true;
                    perm = String.valueOf(ri.serviceInfo.permission);
                    meta = ri.serviceInfo.metaData != null
                        && ri.serviceInfo.metaData.containsKey("android.voice_interaction");
                }
            }
            r.put("serviceRegistered", found);
            r.put("serviceMetaData", meta);
            r.put("servicePermission", perm);
            call.resolve(r);
        } catch (Exception e) {
            call.reject("Diagnose failed: " + e.getMessage());
        }
    }
}
