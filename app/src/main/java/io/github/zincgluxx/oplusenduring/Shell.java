package io.github.zincgluxx.oplusenduring;

import java.io.BufferedReader;
import java.io.InputStreamReader;

/** 最小化 root shell 封装（仅用于重启目标引擎，需 KernelSU/Magisk）。 */
public final class Shell {

    private Shell() {}

    public static Result run(String command) {
        try {
            Process p = Runtime.getRuntime().exec(new String[]{"su", "-c", command});
            StringBuilder out = new StringBuilder();
            try (BufferedReader r = new BufferedReader(
                    new InputStreamReader(p.getInputStream()))) {
                String line;
                while ((line = r.readLine()) != null) {
                    out.append(line).append('\n');
                }
            }
            int code = p.waitFor();
            return new Result(code, out.toString().trim());
        } catch (Exception e) {
            return new Result(-1, String.valueOf(e));
        }
    }

    public static class Result {
        public final int exitCode;
        public final String output;

        Result(int exitCode, String output) {
            this.exitCode = exitCode;
            this.output = output;
        }

        public boolean ok() {
            return exitCode == 0;
        }
    }
}
