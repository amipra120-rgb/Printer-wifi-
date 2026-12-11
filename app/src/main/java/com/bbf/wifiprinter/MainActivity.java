package com.bbf.wifiprinter;

import android.annotation.SuppressLint;
import android.os.Bundle;
import android.os.StrictMode;
import android.util.Base64;
import android.webkit.JavascriptInterface;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import androidx.appcompat.app.AppCompatActivity;

import org.json.JSONArray;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

public class MainActivity extends AppCompatActivity {

    @SuppressLint("SetJavaScriptEnabled")
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        // Allow local LAN socket operations
        StrictMode.ThreadPolicy policy = new StrictMode.ThreadPolicy.Builder().permitAll().build();
        StrictMode.setThreadPolicy(policy);

        WebView webView = new WebView(this);
        setContentView(webView);

        WebSettings settings = webView.getSettings();
        settings.setJavaScriptEnabled(true);
        settings.setDomStorageEnabled(true);
        settings.setAllowFileAccess(true);

        webView.setWebViewClient(new WebViewClient());
        webView.addJavascriptInterface(new PrinterBridge(), "AndroidPrinter");

        // Load index.html from app/src/main/assets/index.html
        webView.loadUrl("file:///android_asset/index.html");
    }

    public static class PrinterBridge {

        @JavascriptInterface
        public String testConnection(String ip, int port) {
            try (Socket socket = new Socket()) {
                socket.connect(new InetSocketAddress(ip, port), 1500);
                return "OK";
            } catch (Exception e) {
                return e.getMessage();
            }
        }

        @JavascriptInterface
        public String sendBase64ToWiFi(String ip, int port, String base64Data) {
            try (Socket socket = new Socket()) {
                socket.connect(new InetSocketAddress(ip, port), 2500);
                byte[] bytes = Base64.decode(base64Data, Base64.DEFAULT);
                OutputStream out = socket.getOutputStream();
                out.write(bytes);
                out.flush();
                return "OK";
            } catch (Exception e) {
                return e.getMessage();
            }
        }

        // Fast multi-threaded scan for Port 9100 on 192.168.1.1 - .254
        @JavascriptInterface
        public String scanSubnet(String subnet, int port) {
            JSONArray found = new JSONArray();
            ExecutorService pool = Executors.newFixedThreadPool(40);
            List<Future<String>> futures = new ArrayList<>();

            for (int i = 1; i <= 254; i++) {
                final String testIp = subnet + "." + i;
                futures.add(pool.submit(new Callable<String>() {
                    @Override
                    public String call() {
                        try (Socket s = new Socket()) {
                            s.connect(new InetSocketAddress(testIp, port), 350);
                            return testIp;
                        } catch (Exception ignored) {
                            return null;
                        }
                    }
                }));
            }

            for (Future<String> f : futures) {
                try {
                    String ip = f.get();
                    if (ip != null) found.put(ip);
                } catch (Exception ignored) {}
            }
            pool.shutdown();
            return found.toString();
        }
    }
}
