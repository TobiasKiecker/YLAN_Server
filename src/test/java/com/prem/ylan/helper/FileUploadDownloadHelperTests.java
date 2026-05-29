package com.prem.ylan.helper;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.stereotype.Component;

import java.io.File;
import java.io.FileWriter;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.*;

class FileUploadDownloadHelperTests {

    private FileUploadDownloadHelper fileUploadDownloadHelper;

    @TempDir
    Path tempDir;

    @BeforeEach
    void setUp() {
        fileUploadDownloadHelper = new FileUploadDownloadHelper();
    }

    // ==================== Upload Tests ====================

    @Test
    void testUploadFileSuccessfully() throws IOException {
        // Arrange
        MockMultipartFile mockFile = new MockMultipartFile(
                "file",
                "test.txt",
                "text/plain",
                "Hello World".getBytes(StandardCharsets.UTF_8)
        );

        // Act
        ResponseEntity<String> response = fileUploadDownloadHelper.uploadFile(
                tempDir.toString(),
                mockFile
        );

        // Assert
        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertTrue(response.getBody().contains("File uploaded successfully"));

        // Verify file was actually created
        File[] files = tempDir.toFile().listFiles();
        assertNotNull(files);
        assertEquals(1, files.length);

        // Verify file content
        String content = Files.readString(files[0].toPath());
        assertEquals("Hello World", content);
    }

    @Test
    void testUploadFileWithEmptyFile() {
        // Arrange
        MockMultipartFile emptyFile = new MockMultipartFile(
                "file",
                "empty.txt",
                "text/plain",
                new byte[0]
        );

        // Act
        ResponseEntity<String> response = fileUploadDownloadHelper.uploadFile(
                tempDir.toString(),
                emptyFile
        );

        // Assert
        assertEquals(HttpStatus.BAD_REQUEST, response.getStatusCode());
        assertEquals("Please select a file to upload", response.getBody());
    }

    @Test
    void testUploadFileWithLargeContent() throws IOException {
        // Arrange
        byte[] largeContent = new byte[1024 * 1024]; // 1 MB
        for (int i = 0; i < largeContent.length; i++) {
            largeContent[i] = (byte) (i % 256);
        }
        MockMultipartFile largeFile = new MockMultipartFile(
                "file",
                "large.bin",
                "application/octet-stream",
                largeContent
        );

        // Act
        ResponseEntity<String> response = fileUploadDownloadHelper.uploadFile(
                tempDir.toString(),
                largeFile
        );

        // Assert
        assertEquals(HttpStatus.OK, response.getStatusCode());

        // Verify file size
        File[] files = tempDir.toFile().listFiles();
        assertNotNull(files);
        assertEquals(1, files.length);
        assertEquals(1024 * 1024, files[0].length());
    }

    // ==================== Download Tests ====================

    @Test
    void testDownloadFileSuccessfully() throws IOException {
        // Arrange
        String testContent = "Download test content";
        String fileName = "test_download.txt";
        File testFile = new File(tempDir.toFile(), fileName);
        Files.write(testFile.toPath(), testContent.getBytes(StandardCharsets.UTF_8));

        // Act
        ResponseEntity<byte[]> response = fileUploadDownloadHelper.downloadFile(
                tempDir.toString(),
                fileName
        );

        // Assert
        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertNotNull(response.getBody());
        assertEquals(testContent, new String(response.getBody(), StandardCharsets.UTF_8));

        // Verify headers
        HttpHeaders headers = response.getHeaders();
        assertNotNull(headers.getContentDisposition());
    }

    @Test
    void testDownloadFileNotFound() {
        // Act
        ResponseEntity<byte[]> response = fileUploadDownloadHelper.downloadFile(
                tempDir.toString(),
                "nonexistent.txt"
        );

        // Assert
        assertEquals(HttpStatus.NOT_FOUND, response.getStatusCode());
    }

    @Test
    void testDownloadFileWithDirectoryTraversal() throws IOException {
        // Arrange - create a file outside temp directory
        String maliciousFileName = "../../../etc/passwd";

        // Act
        ResponseEntity<byte[]> response = fileUploadDownloadHelper.downloadFile(
                tempDir.toString(),
                maliciousFileName
        );

        // Assert
        assertEquals(HttpStatus.BAD_REQUEST, response.getStatusCode());
    }

    @Test
    void testDownloadFilePreventDirectoryAccess() throws IOException {
        // Arrange
        File subDir = new File(tempDir.toFile(), "subdir");
        subDir.mkdir();

        // Act
        ResponseEntity<byte[]> response = fileUploadDownloadHelper.downloadFile(
                tempDir.toString(),
                "subdir"
        );

        // Assert
        assertEquals(HttpStatus.NOT_FOUND, response.getStatusCode());
    }

    @Test
    void testDownloadLargeFile() throws IOException {
        // Arrange
        byte[] largeContent = new byte[1024 * 1024]; // 1 MB
        for (int i = 0; i < largeContent.length; i++) {
            largeContent[i] = (byte) (i % 256);
        }
        String fileName = "large_download.bin";
        File largeFile = new File(tempDir.toFile(), fileName);
        Files.write(largeFile.toPath(), largeContent);

        // Act
        ResponseEntity<byte[]> response = fileUploadDownloadHelper.downloadFile(
                tempDir.toString(),
                fileName
        );

        // Assert
        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertNotNull(response.getBody());
        assertEquals(1024 * 1024, response.getBody().length);

        // Verify content integrity
        for (int i = 0; i < largeContent.length; i++) {
            assertEquals(largeContent[i], response.getBody()[i],
                    "Byte mismatch at position " + i);
        }
    }

    @Test
    void testDownloadBinaryFile() throws IOException {
        // Arrange
        byte[] binaryContent = new byte[]{0, 1, 2, 3, -1, -2, -3, -4};
        String fileName = "binary.bin";
        File binaryFile = new File(tempDir.toFile(), fileName);
        Files.write(binaryFile.toPath(), binaryContent);

        // Act
        ResponseEntity<byte[]> response = fileUploadDownloadHelper.downloadFile(
                tempDir.toString(),
                fileName
        );

        // Assert
        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertArrayEquals(binaryContent, response.getBody());
    }

    @Test
    void testDownloadFileWithSpecialCharactersInName() throws IOException {
        // Arrange
        String testContent = "Special chars test";
        String fileName = "test_file-2024.txt";
        File testFile = new File(tempDir.toFile(), fileName);
        Files.write(testFile.toPath(), testContent.getBytes(StandardCharsets.UTF_8));

        // Act
        ResponseEntity<byte[]> response = fileUploadDownloadHelper.downloadFile(
                tempDir.toString(),
                fileName
        );

        // Assert
        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertEquals(testContent, new String(response.getBody(), StandardCharsets.UTF_8));
    }

    // ==================== Round-trip Tests ====================

    @Test
    void testUploadThenDownload() throws IOException {
        // Arrange
        byte[] originalContent = "Round trip test content".getBytes(StandardCharsets.UTF_8);
        MockMultipartFile mockFile = new MockMultipartFile(
                "file",
                "roundtrip.txt",
                "text/plain",
                originalContent
        );

        // Act - Upload
        ResponseEntity<String> uploadResponse = fileUploadDownloadHelper.uploadFile(
                tempDir.toString(),
                mockFile
        );

        assertEquals(HttpStatus.OK, uploadResponse.getStatusCode());

        // Extract uploaded filename
        File[] uploadedFiles = tempDir.toFile().listFiles();
        assertNotNull(uploadedFiles);
        assertEquals(1, uploadedFiles.length);
        String uploadedFileName = uploadedFiles[0].getName();

        // Act - Download
        ResponseEntity<byte[]> downloadResponse = fileUploadDownloadHelper.downloadFile(
                tempDir.toString(),
                uploadedFileName
        );

        // Assert
        assertEquals(HttpStatus.OK, downloadResponse.getStatusCode());
        assertArrayEquals(originalContent, downloadResponse.getBody());
    }
}

