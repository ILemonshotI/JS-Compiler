package lexer;

import org.antlr.v4.runtime.CharStream;
import org.antlr.v4.runtime.CharStreams;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.function.Function;

/**
 * Main                   -> lexes tests/all_special_cases.js
 * Main a.js b.js         -> lexes the given files
 * Main --save file.js    -> also saves the output to tests/expected/file.txt
 * Main --type            -> type or paste code in the console, END lexes it, QUIT stops
 */
public class Main {

    private static final String DEFAULT_FILE = "tests/all_special_cases.js";

    public static void main(String[] args) throws IOException {
        run(args, DEFAULT_FILE, Paths.get("tests", "expected"), LexerRunner::run);
    }

    // parser.Main uses this too, with its own files and runner
    public static void run(String[] args, String defaultFile, Path expectedDir,
                           Function<CharStream, String> runner) throws IOException {
        // so non-ascii chars print right on windows
        PrintStream console = new PrintStream(System.out, true, StandardCharsets.UTF_8);

        if (args.length > 0 && args[0].equals("--type")) {
            typeCode(console, runner);
            return;
        }

        boolean save = false;
        java.util.List<String> files = new java.util.ArrayList<>();
        for (String arg : args) {
            if (arg.equals("--save")) save = true;
            else files.add(arg);
        }
        if (files.isEmpty()) files.add(defaultFile);

        for (String file : files) {
            Path path = Paths.get(file);
            if (!Files.exists(path)) {
                console.println("File not found: " + path.toAbsolutePath());
                continue;
            }

            String result = runner.apply(CharStreams.fromPath(path, StandardCharsets.UTF_8));

            if (files.size() > 1) console.println("===== " + file + " =====");
            console.print(result);

            if (save) {
                String name = path.getFileName().toString().replaceAll("\\.js$", "") + ".txt";
                Path target = expectedDir.resolve(name);
                Files.createDirectories(target.getParent());
                Files.writeString(target, result, StandardCharsets.UTF_8);
                console.println("(saved to " + target + ")");
            }
        }
    }

    // for testing by hand: keep reading code until a line with just END, run it, repeat
    private static void typeCode(PrintStream console, Function<CharStream, String> runner) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in, StandardCharsets.UTF_8));

        while (true) {
            console.println("Type or paste JavaScript code. Write END on its own line to run it, QUIT to stop:");
            StringBuilder code = new StringBuilder();
            String line;
            while ((line = in.readLine()) != null) {
                if (line.trim().equals("QUIT")) return;
                if (line.trim().equals("END")) break;
                code.append(line).append("\n");
            }

            if (code.length() > 0) {
                console.print(runner.apply(CharStreams.fromString(code.toString())));
                console.println();
            }
            if (line == null) return;   // input closed
        }
    }
}
