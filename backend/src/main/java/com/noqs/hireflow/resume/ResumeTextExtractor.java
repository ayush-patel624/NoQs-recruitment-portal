package com.noqs.hireflow.resume;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import org.apache.tika.Tika;
import org.apache.tika.exception.TikaException;
import org.springframework.stereotype.Component;

/** Extracts plain text from PDF and DOCX resumes using Apache Tika. */
@Component
public class ResumeTextExtractor {

    private final Tika tika = new Tika();

    public ResumeTextExtractor() {
        tika.setMaxStringLength(50_000);
    }

    public String extract(Path file) throws IOException, TikaException {
        try (var in = Files.newInputStream(file)) {
            // PostgreSQL text columns reject NUL characters.
            return tika.parseToString(in).replace("\u0000", "").trim();
        }
    }
}