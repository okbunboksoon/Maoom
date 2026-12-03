package maoomWeb.ire.user.service;

import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockMultipartFile;

class BerAsisTobeSentenceImportServiceTest {

    @Test
    void rejectsToBeWithoutAsIs() {
        assertThatThrownBy(() -> BerSentenceInputValidation.check(" ", "New sentence", 7))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("7행 As-is");
    }

    @Test
    void rejectsConflictingToBeForSameNormalizedHash() {
        var first = new maoomWeb.ire.user.dto.BerAsisTobePair();
        first.setHash("same-hash");
        first.setOldText("Before");
        first.setNewText("After 1");
        var second = new maoomWeb.ire.user.dto.BerAsisTobePair();
        second.setHash("same-hash");
        second.setOldText("Before");
        second.setNewText("After 2");
        assertThatThrownBy(() -> BerAsisTobeSentenceImportService.uniqueUploadPairs(
                java.util.List.of(first, second)))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("After 1")
                .hasMessageContaining("After 2");
        org.assertj.core.api.Assertions.assertThat(
                BerAsisTobeSentenceImportService.uniqueUploadPairs(java.util.List.of(first, first)))
                .containsExactly(first);
    }

    @Test
    void rejectsInvalidXlsxBeforeBatchExecution() {
        BerAsisTobeSentenceImportService service =
                new BerAsisTobeSentenceImportService(
                        null,
                        null,
                        null,
                        null,
                        null);
        MockMultipartFile file = new MockMultipartFile(
                "file",
                "sample.xlsx",
                "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
                new byte[]{1, 2, 3});

        assertThatThrownBy(() -> service.importSentenceExcel(
                "EU",
                file,
                "admin"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("XLSX");
    }

    @Test
    void previewsNamedWorksheetAfterChangedSheet() throws Exception {
        try (var workbook = new org.apache.poi.xssf.usermodel.XSSFWorkbook();
             var bytes = new java.io.ByteArrayOutputStream()) {
            workbook.createSheet("Changed");
            var sheet = workbook.createSheet(BerSentenceWorkbook.SHEET_NAME);
            var header = sheet.createRow(0);
            header.createCell(0).setCellValue("no");
            header.createCell(1).setCellValue("sentence");
            header.createCell(2).setCellValue("to-be");
            var candidate = sheet.createRow(1);
            candidate.createCell(1).setCellValue("Before & after");
            candidate.createCell(2).setCellValue("Updated");
            sheet.createRow(2).createCell(1).setCellValue("Not edited");
            workbook.write(bytes);

            var file = new MockMultipartFile("file", "excel-change-report.xlsx",
                    "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
                    bytes.toByteArray());
            var service = new BerAsisTobeSentenceImportService(null, null, null, null, null);
            var preview = service.previewWorkbook("EU", file);

            org.assertj.core.api.Assertions.assertThat(preview)
                    .isEqualTo(new BerAsisTobeSentenceImportService.WorkbookPreview(
                            "EU", BerSentenceWorkbook.SHEET_NAME, 1, 1));
        }
    }

    @Test
    void rejectsNumericXmlValueBeforeBatchExecution() {
        var file = new MockMultipartFile("file", "excel.xml", "application/xml", """
                <Workbook xmlns="urn:schemas-microsoft-com:office:spreadsheet"
                          xmlns:ss="urn:schemas-microsoft-com:office:spreadsheet">
                  <Worksheet><Table>
                    <Row><Cell><Data>no</Data></Cell><Cell><Data>sentence</Data></Cell><Cell><Data>to-be</Data></Cell></Row>
                    <Row ss:Index="7"><Cell ss:Index="2"><Data>12 V</Data></Cell><Cell><Data> 001 </Data></Cell></Row>
                  </Table></Worksheet>
                </Workbook>
                """.getBytes(java.nio.charset.StandardCharsets.UTF_8));
        var service = new BerAsisTobeSentenceImportService(null, null, null, null, null);
        assertThatThrownBy(() -> service.importSentenceExcel("EU", file, "admin"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("7행 To-be");
    }

    @Test
    void rejectsNumericXlsxValueOnlyWhenImporting() throws Exception {
        try (var workbook = new org.apache.poi.xssf.usermodel.XSSFWorkbook();
             var bytes = new java.io.ByteArrayOutputStream()) {
            var sheet = workbook.createSheet(BerSentenceWorkbook.SHEET_NAME);
            var header = sheet.createRow(0);
            header.createCell(0).setCellValue("sentence");
            header.createCell(1).setCellValue("to-be");
            var row = sheet.createRow(2);
            row.createCell(0).setCellValue(123);
            row.createCell(1).setCellValue("3단계");
            workbook.write(bytes);
            var file = new MockMultipartFile("file", "report.xlsx",
                    "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
                    bytes.toByteArray());
            var service = new BerAsisTobeSentenceImportService(null, null, null, null, null);
            org.assertj.core.api.Assertions.assertThat(service.previewWorkbook("EU", file).candidateCount())
                    .isEqualTo(1);
            assertThatThrownBy(() -> service.importSentenceExcel("EU", file, "admin"))
                    .isInstanceOf(IllegalArgumentException.class)
                    .hasMessageContaining("3행 As-is");
        }
    }

    @Test
    void rejectsUnsupportedRegionBeforeBatchExecution() {
        BerAsisTobeSentenceImportService service =
                new BerAsisTobeSentenceImportService(
                        null,
                        null,
                        null,
                        null,
                        null);
        MockMultipartFile file = new MockMultipartFile(
                "file",
                "excel.xml",
                "application/xml",
                "<Workbook/>".getBytes());

        assertThatThrownBy(() -> service.importSentenceExcel(
                "KR",
                file,
                "admin"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("EU, EU_RG 또는 US");
    }
}
