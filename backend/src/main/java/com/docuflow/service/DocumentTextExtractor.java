package com.docuflow.service;

import com.docuflow.domain.enums.UserTier;
import com.docuflow.domain.exception.FileTooLargeException;
import com.docuflow.domain.exception.InvalidDocumentException;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.text.PDFTextStripper;
import org.apache.poi.xwpf.extractor.XWPFWordExtractor;
import org.apache.poi.xwpf.usermodel.XWPFDocument;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.Locale;
import java.util.Set;

@Service
public class DocumentTextExtractor {

    public static final long FREE_MAX_FILE_BYTES = 2L * 1024 * 1024;
    public static final long PRO_MAX_FILE_BYTES = 10L * 1024 * 1024;
    private static final int MIN_EXTRACTED_CHARS = 20;
    private static final Set<String> SUPPORTED_EXTENSIONS = Set.of(".pdf", ".docx", ".txt", ".md", ".json");

    public String extractText(MultipartFile file, UserTier tier) {
        if (file == null || file.isEmpty()) {
            throw new InvalidDocumentException("Tệp tải lên không được để trống");
        }

        String originalName = file.getOriginalFilename();
        if (originalName == null || originalName.isBlank()) {
            throw new InvalidDocumentException("Tên tệp không hợp lệ");
        }

        String normalizedName = originalName.trim();
        if (normalizedName.length() > 255) {
            throw new InvalidDocumentException("Tên tệp không được vượt quá 255 ký tự");
        }

        String lowerName = normalizedName.toLowerCase(Locale.ROOT);
        String extension = SUPPORTED_EXTENSIONS.stream()
                .filter(lowerName::endsWith)
                .findFirst()
                .orElseThrow(() -> new InvalidDocumentException(
                        "Định dạng tệp không được hỗ trợ. Chỉ chấp nhận: .pdf, .docx, .txt, .md, .json"
                ));

        long maxBytes = tier == UserTier.PRO ? PRO_MAX_FILE_BYTES : FREE_MAX_FILE_BYTES;
        if (file.getSize() > maxBytes) {
            long maxMb = maxBytes / (1024 * 1024);
            throw new FileTooLargeException("Dung lượng tệp vượt quá giới hạn " + maxMb + " MB của gói " + tier.name());
        }

        String extracted;
        try {
            extracted = switch (extension) {
                case ".pdf" -> extractPdf(file);
                case ".docx" -> extractDocx(file);
                default -> new String(file.getBytes(), StandardCharsets.UTF_8);
            };
        } catch (IOException ex) {
            throw new InvalidDocumentException("Không thể đọc nội dung tệp. Tệp có thể bị hỏng hoặc được đặt mật khẩu.");
        }

        String cleaned = extracted == null ? "" : extracted.trim();
        if (cleaned.length() < MIN_EXTRACTED_CHARS) {
            throw new InvalidDocumentException(
                    "Nội dung văn bản bóc tách từ tệp quá ngắn (tối thiểu " + MIN_EXTRACTED_CHARS + " ký tự)"
            );
        }
        return cleaned;
    }

    private String extractPdf(MultipartFile file) throws IOException {
        try (PDDocument document = Loader.loadPDF(file.getBytes())) {
            PDFTextStripper stripper = new PDFTextStripper();
            return stripper.getText(document);
        }
    }

    private String extractDocx(MultipartFile file) throws IOException {
        try (InputStream is = file.getInputStream();
             XWPFDocument doc = new XWPFDocument(is);
             XWPFWordExtractor extractor = new XWPFWordExtractor(doc)) {
            return extractor.getText();
        }
    }
}
