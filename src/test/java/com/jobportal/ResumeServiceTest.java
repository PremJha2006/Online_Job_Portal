package com.jobportal;

import com.jobportal.model.SystemSettings;
import com.jobportal.service.ResumeService;
import com.jobportal.service.ResumeService.ResumeUploadResult;
import com.jobportal.service.ResumeService.ResumeValidationException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.*;

public class ResumeServiceTest {
    private ResumeService resumeService;
    private SystemSettings settings;

    @BeforeEach
    void setUp() throws Exception {
        Path tempRoot = Files.createTempDirectory("jp-resume-test");
        resumeService = new ResumeService(tempRoot.toString());
        settings = new SystemSettings();
        settings.setMaxResumeSizeMB(1);
    }

    @Test
    void storeResume_acceptsValidPdfAndGeneratesSafeUuidName() throws Exception {
        byte[] pdfBytes = "%PDF-1.4\nSample Resume Content".getBytes(StandardCharsets.UTF_8);
        ResumeUploadResult res = resumeService.storeResume("u-seeker-1", "My Resume (Final).pdf", pdfBytes, settings);

        assertTrue(res.getStoredFileName().startsWith("resume_u-seeker-1_"));
        assertTrue(res.getStoredFileName().endsWith(".pdf"));
        assertNotNull(resumeService.readResumeBytes(res.getStoredFileName()));
    }

    @Test
    void storeResume_rejectsInvalidExtensionsAndSpoofedMagicBytes() {
        byte[] scriptBytes = "#!/bin/sh\necho pwned".getBytes(StandardCharsets.UTF_8);
        assertThrows(ResumeValidationException.class,
            () -> resumeService.storeResume("u-1", "exploit.sh", scriptBytes, settings));
        assertThrows(ResumeValidationException.class,
            () -> resumeService.storeResume("u-1", "fake.pdf", scriptBytes, settings));
    }

    @Test
    void storeResume_rejectsOversizedFilesAndPathTraversal() {
        byte[] oversized = new byte[(2 * 1024 * 1024)];
        oversized[0] = '%'; oversized[1] = 'P'; oversized[2] = 'D'; oversized[3] = 'F'; oversized[4] = '-';
        assertThrows(ResumeValidationException.class,
            () -> resumeService.storeResume("u-1", "huge.pdf", oversized, settings));

        byte[] validPdf = "%PDF-1.4\nok".getBytes(StandardCharsets.UTF_8);
        assertThrows(ResumeValidationException.class,
            () -> resumeService.storeResume("u-1", "../../evil.pdf", validPdf, settings));
        assertThrows(ResumeValidationException.class,
            () -> resumeService.resolveSafePath("..\\..\\windows\\system32\\cmd.exe"));
    }
}
