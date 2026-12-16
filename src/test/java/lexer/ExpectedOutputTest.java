package lexer;

import org.antlr.v4.runtime.CharStream;
import org.antlr.v4.runtime.CharStreams;
import org.junit.jupiter.api.DynamicTest;
import org.junit.jupiter.api.TestFactory;
import parser.ParserRunner;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.List;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Lexes every tests/X.js and compares it with tests/expected/X.txt.
 * Same for the parser with tests/parser/X.js and tests/parser/expected/X.txt.
 * New expected files come from Main --save, check them by hand first.
 */
class ExpectedOutputTest {

    @TestFactory
    Stream<DynamicTest> lexerFiles() throws IOException {
        return compareAll(Paths.get("tests"), LexerRunner::run);
    }

    @TestFactory
    Stream<DynamicTest> parserFiles() throws IOException {
        return compareAll(Paths.get("tests", "parser"), ParserRunner::run);
    }

    private static Stream<DynamicTest> compareAll(Path folder, Function<CharStream, String> runner) throws IOException {
        List<Path> jsFiles;
        try (Stream<Path> files = Files.list(folder)) {
            jsFiles = files.filter(p -> p.toString().endsWith(".js")).sorted().collect(Collectors.toList());
        }
        assertTrue(!jsFiles.isEmpty(), "no .js files found in " + folder.toAbsolutePath());

        return jsFiles.stream().map(js -> DynamicTest.dynamicTest(js.getFileName().toString(), () -> {
            String name = js.getFileName().toString().replaceAll("\\.js$", "") + ".txt";
            Path expectedFile = folder.resolve("expected").resolve(name);
            assertTrue(Files.exists(expectedFile),
                    "missing " + expectedFile + "  (generate it with: Main --save " + js + ")");

            String expected = Files.readString(expectedFile, StandardCharsets.UTF_8);
            String actual = runner.apply(CharStreams.fromPath(js, StandardCharsets.UTF_8));

            // ignore line ending differences
            assertEquals(normalize(expected), normalize(actual), "output changed for " + js);
        }));
    }

    private static String normalize(String s) {
        return s.replace("\r\n", "\n").replace("\\r", "").trim();
    }
}
