package com.docuflow.service;

import com.docuflow.domain.enums.UserTier;
import com.docuflow.domain.exception.FileTooLargeException;
import com.docuflow.domain.exception.InvalidDocumentException;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDPageContentStream;
import org.apache.pdfbox.pdmodel.font.PDType1Font;
import org.apache.pdfbox.pdmodel.font.Standard14Fonts;
import org.apache.poi.xwpf.usermodel.XWPFDocument;
import org.apache.poi.xwpf.usermodel.XWPFParagraph;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockMultipartFile;

import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;

import static org.junit.jupiter.api.Assertions.*;

class DocumentTextExtractorTest {

    private DocumentTextExtractor extractor;

    @BeforeEach
    void setUp() {
        extractor = new DocumentTextExtractor();
    }

    @Test
    void extractText_TxtFile_ShouldReturnUtf8Content() {
        String content = "Senior Java Backend Engineer with 5 years of Spring Boot experience";
        MockMultipartFile file = new MockMultipartFile(
                "file", "cv.txt", "text/plain", content.getBytes(StandardCharsets.UTF_8)
        );

        String extracted = extractor.extractText(file, UserTier.FREE);

        assertEquals(content, extracted);
    }

    @Test
    void extractText_PdfFile_ShouldExtractTextSuccessfully() throws Exception {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        try (PDDocument doc = new PDDocument()) {
            PDPage page = new PDPage();
            doc.addPage(page);
            try (PDPageContentStream cs = new PDPageContentStream(doc, page)) {
                cs.beginText();
                cs.setFont(new PDType1Font(Standard14Fonts.FontName.HELVETICA), 12);
                cs.newLineAtOffset(50, 700);
                cs.showText("DocuFlow AI PDF Resume Extraction Test Content 2026");
                cs.endText();
            }
            doc.save(out);
        }

        MockMultipartFile file = new MockMultipartFile(
                "file", "resume.pdf", "application/pdf", out.toByteArray()
        );

        String extracted = extractor.extractText(file, UserTier.FREE);

        assertTrue(extracted.contains("DocuFlow AI PDF Resume Extraction Test Content 2026"));
    }

    @Test
    void extractText_DocxFile_ShouldExtractTextSuccessfully() throws Exception {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        try (XWPFDocument doc = new XWPFDocument()) {
            XWPFParagraph p = doc.createParagraph();
            p.createRun().setText("Contract Agreement between Party A and Party B for software services.");
            doc.write(out);
        }

        MockMultipartFile file = new MockMultipartFile(
                "file", "contract.docx",
                "application/vnd.openxmlformats-officedocument.wordprocessingml.document",
                out.toByteArray()
        );

        String extracted = extractor.extractText(file, UserTier.PRO);

        assertTrue(extracted.contains("Contract Agreement between Party A and Party B"));
    }

    @Test
    void extractText_UnsupportedExtension_ShouldThrowInvalidDocument() {
        MockMultipartFile file = new MockMultipartFile(
                "file", "malware.exe", "application/octet-stream",
                "Some content longer than twenty characters".getBytes(StandardCharsets.UTF_8)
        );

        assertThrows(InvalidDocumentException.class, () -> extractor.extractText(file, UserTier.PRO));
    }

    @Test
    void extractText_ExceedsFree2MbLimit_ShouldThrowFileTooLargeForFreeButAllowPro() {
        byte[] payload = "A".repeat(2 * 1024 * 1024 + 100).getBytes(StandardCharsets.UTF_8);
        MockMultipartFile file = new MockMultipartFile("file", "big.txt", "text/plain", payload);

        assertThrows(FileTooLargeException.class, () -> extractor.extractText(file, UserTier.FREE));
        assertDoesNotThrow(() -> extractor.extractText(file, UserTier.PRO));
    }

    @Test
    void extractText_TooShortContent_ShouldThrowInvalidDocument() {
        MockMultipartFile file = new MockMultipartFile(
                "file", "short.txt", "text/plain", "Too short".getBytes(StandardCharsets.UTF_8)
        );

        assertThrows(InvalidDocumentException.class, () -> extractor.extractText(file, UserTier.FREE));
    }
}
