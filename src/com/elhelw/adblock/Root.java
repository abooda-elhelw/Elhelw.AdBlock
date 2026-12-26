package com.elhelw.adblock;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.OutputStream;

/** Runs shell commands through su and returns exit code plus output. */
public final class Root {

    public static final class Result {
        public final int code;
        public final String out;

        Result(int code, String out) {
            this.code = code;
            this.out = out;
        }

        public String toString() {
            return "exit=" + code + " " + out.trim();
        }
    }

    public static Result su(String cmd) {
        return exec(new String[]{"su", "-c", cmd}, null);
    }

    public static Result su(String cmd, String stdin) {
        byte[] b;
        try {
            b = stdin.getBytes("UTF-8");
        } catch (Exception e) {
            b = stdin.getBytes();
        }
        return exec(new String[]{"su", "-c", cmd}, b);
    }

    private static Result exec(String[] argv, byte[] stdin) {
        Process p = null;
        try {
            p = new ProcessBuilder(argv).redirectErrorStream(true).start();
            OutputStream os = p.getOutputStream();
            if (stdin != null && stdin.length > 0) {
                os.write(stdin);
            }
            os.flush();
            os.close();

            ByteArrayOutputStream bo = new ByteArrayOutputStream();
            InputStream is = p.getInputStream();
            byte[] buf = new byte[8192];
            int n;
            while ((n = is.read(buf)) > 0) {
                bo.write(buf, 0, n);
            }
            int code = p.waitFor();
            return new Result(code, new String(bo.toByteArray(), "UTF-8"));
        } catch (Exception e) {
            return new Result(-1, "error: " + e);
        } finally {
            if (p != null) {
                p.destroy();
            }
        }
    }

    public static boolean isRooted() {
        Result r = su("id");
        return r.code == 0 && r.out.contains("uid=0");
    }
}
