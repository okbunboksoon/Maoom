package maoomWeb.ire.user.service;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

import javax.xml.stream.XMLOutputFactory;
import javax.xml.stream.XMLStreamException;
import javax.xml.stream.XMLStreamWriter;

import org.apache.poi.ss.usermodel.DataFormatter;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.springframework.web.multipart.MultipartFile;

record BerSentenceWorkbook(List<SentencePair> pairs, int skippedCount) {
    static final String SHEET_NAME = "SentenceList(db 없는 문장)";
    private static final String NS = "urn:schemas-microsoft-com:office:spreadsheet";

    record SentencePair(String oldText, String newText) {}

    static BerSentenceWorkbook read(MultipartFile file, boolean validateNumbers) {
        try (var input = file.getInputStream(); var workbook = new XSSFWorkbook(input)) {
            var sheet = workbook.getSheet(SHEET_NAME);
            if (sheet == null) {
                throw new IllegalArgumentException("대상 시트가 없습니다: " + SHEET_NAME);
            }
            var formatter = new DataFormatter();
            formatter.setUseCachedValuesForFormulaCells(true);
            Row header = sheet.getRow(0);
            int oldColumn = column(header, formatter, "sentence");
            int newColumn = column(header, formatter, "to-be");
            List<SentencePair> pairs = new ArrayList<>();
            int skipped = 0;
            for (Row row : sheet) {
                if (row.getRowNum() == 0) {
                    continue;
                }
                String oldText = formatter.formatCellValue(row.getCell(oldColumn));
                String newText = formatter.formatCellValue(row.getCell(newColumn));
                if (validateNumbers) {
                    BerSentenceInputValidation.check(oldText, newText, row.getRowNum() + 1);
                }
                if (oldText.isBlank() && newText.isBlank()) {
                    continue;
                }
                if (oldText.isBlank() || newText.isBlank()) {
                    skipped++;
                    continue;
                }
                pairs.add(new SentencePair(oldText, newText));
            }
            return new BerSentenceWorkbook(List.copyOf(pairs), skipped);
        } catch (IOException | org.apache.poi.openxml4j.exceptions.NotOfficeXmlFileException exception) {
            throw new IllegalArgumentException("XLSX 파일을 읽을 수 없습니다.", exception);
        }
    }

    private static int column(Row header, DataFormatter formatter, String name) {
        if (header != null) {
            int found = -1;
            for (var cell : header) {
                if (name.equalsIgnoreCase(formatter.formatCellValue(cell).strip())) {
                    if (found >= 0) {
                        throw new IllegalArgumentException("중복된 헤더: " + name);
                    }
                    found = cell.getColumnIndex();
                }
            }
            if (found >= 0) {
                return found;
            }
        }
        throw new IllegalArgumentException("필수 헤더가 없습니다: " + name);
    }

    void writeBatchInput(Path path) throws IOException, XMLStreamException {
        try (var output = Files.newOutputStream(path)) {
            var writer = XMLOutputFactory.newFactory().createXMLStreamWriter(output, "UTF-8");
            try {
                writer.writeStartDocument("UTF-8", "1.0");
                writer.writeStartElement("Workbook");
                writer.writeDefaultNamespace(NS);
                writer.writeNamespace("ss", NS);
                writer.writeStartElement("Worksheet");
                writer.writeAttribute("ss", NS, "Name", SHEET_NAME);
                writer.writeStartElement("Table");
                writeRow(writer, "sentence", "to-be");
                for (SentencePair pair : pairs) {
                    writeRow(writer, pair.oldText(), pair.newText());
                }
                writer.writeEndDocument();
            } finally {
                writer.close();
            }
        }
    }

    private static void writeRow(XMLStreamWriter writer, String oldText, String newText)
            throws XMLStreamException {
        writer.writeStartElement("Row");
        for (String value : List.of(oldText, newText)) {
            writer.writeStartElement("Cell");
            writer.writeStartElement("Data");
            writer.writeAttribute("ss", NS, "Type", "String");
            writer.writeCharacters(value);
            writer.writeEndElement();
            writer.writeEndElement();
        }
        writer.writeEndElement();
    }
}
