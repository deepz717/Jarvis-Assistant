package com.example.jarvis;

import android.content.Context;
import android.os.AsyncTask;
import android.util.Log;

import org.vosk.Model;

import java.io.BufferedInputStream;
import java.io.BufferedOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

public class StorageService {

    public interface ModelResult {
        void onSuccess(Model model);
        void onFailure(IOException e);
    }

    public static void unpack(Context context, String assetName, String targetDir,
                              ModelResult callback) {
        new UnpackTask(context, assetName, targetDir, callback).execute();
    }

    private static class UnpackTask extends AsyncTask<Void, Void, Object> {
        private final Context context;
        private final String assetName;
        private final String targetDir;
        private final ModelResult callback;

        UnpackTask(Context context, String assetName, String targetDir, ModelResult callback) {
            this.context = context;
            this.assetName = assetName;
            this.targetDir = targetDir;
            this.callback = callback;
        }

        @Override
        protected Object doInBackground(Void... voids) {
            try {
                File modelDir = new File(context.getFilesDir(), targetDir);
                if (modelDir.exists() && modelDir.listFiles() != null && modelDir.listFiles().length > 0) {
                    // Model already unpacked
                    return new Model(modelDir.getAbsolutePath());
                }

                // Create target directory
                modelDir.mkdirs();

                // Copy from assets
                copyAssets(context, assetName, modelDir);

                // Create Model
                return new Model(modelDir.getAbsolutePath());
            } catch (IOException e) {
                return e;
            }
        }

        @Override
        protected void onPostExecute(Object result) {
            if (result instanceof Model) {
                callback.onSuccess((Model) result);
            } else {
                callback.onFailure((IOException) result);
            }
        }

        private void copyAssets(Context context, String assetDir, File targetDir) throws IOException {
            String[] assets = context.getAssets().list(assetDir);
            if (assets == null || assets.length == 0) {
                // It's a file, not a directory
                copyFile(context, assetDir, new File(targetDir, new File(assetDir).getName()));
                return;
            }

            // It's a directory
            for (String asset : assets) {
                String fullAssetPath = assetDir + "/" + asset;
                File targetFile = new File(targetDir, asset);

                String[] subAssets = context.getAssets().list(fullAssetPath);
                if (subAssets != null && subAssets.length > 0) {
                    // Subdirectory
                    targetFile.mkdirs();
                    copyAssets(context, fullAssetPath, targetFile);
                } else {
                    // File
                    copyFile(context, fullAssetPath, targetFile);
                }
            }
        }

        private void copyFile(Context context, String assetPath, File targetFile) throws IOException {
            try (InputStream in = context.getAssets().open(assetPath);
                 OutputStream out = new FileOutputStream(targetFile)) {

                byte[] buffer = new byte[8192];
                int length;
                while ((length = in.read(buffer)) > 0) {
                    out.write(buffer, 0, length);
                }
            }
        }
    }
}
