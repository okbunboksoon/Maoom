package maoomWeb.ire.user.service;

import java.io.IOException;
import java.util.regex.Pattern;

import javax.xml.parsers.DocumentBuilderFactory;
import javax.xml.parsers.ParserConfigurationException;

import org.springframework.web.multipart.MultipartFile;
import org.w3c.dom.Element;
import org.xml.sax.SAXException;

final class BerSentenceInputValidation {
    private static final String NS = "urn:schemas-microsoft-com:office:spreadsheet";
    private static final Pattern DIGITS = Pattern.compile("[0-9]+");

    private BerSentenceInputValidation() {}

    static void check(String oldText, String newText, int row) {
        checkValue(oldText, "As-is", row);
        checkValue(newText, "To-be", row);
        if (oldText.isBlank() && !newText.isBlank()) {
            throw new IllegalArgumentException(row + "행 As-is가 비어 있어 파일 반영을 취소했습니다.");
        }
    }

    private static void checkValue(String value, String column, int row) {
        if (DIGITS.matcher(value.strip()).matches()) {
            throw new IllegalArgumentException(row + "행 " + column
                    + "에 숫자만 입력되어 파일 반영을 취소했습니다. 값을 수정한 뒤 다시 업로드해 주세요.");
        }
    }

    static void checkExcelXml(MultipartFile file) {
        try (var input = file.getInputStream()) {
            var factory = DocumentBuilderFactory.newInstance();
            factory.setNamespaceAware(true);
            factory.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true);
            var document = factory.newDocumentBuilder().parse(input);
            if (!(document.getElementsByTagNameNS(NS, "Worksheet").item(0) instanceof Element sheet)
                    || !(sheet.getElementsByTagNameNS(NS, "Table").item(0) instanceof Element table)) {
                return;
            }
            var rows = table.getElementsByTagNameNS(NS, "Row");
            if (rows.getLength() == 0) {
                return;
            }
            var header = (Element) rows.item(0);
            int toBeColumn = !cellValue(header, 3).strip().equalsIgnoreCase("to-be")
                    && cellValue(header, 2).strip().equalsIgnoreCase("to-be") ? 2 : 3;
            int rowNumber = rowIndex(header, 1);
            for (int i = 1; i < rows.getLength(); i++) {
                var row = (Element) rows.item(i);
                rowNumber = rowIndex(row, rowNumber + 1);
                check(cellValue(row, toBeColumn - 1), cellValue(row, toBeColumn), rowNumber);
            }
        } catch (IOException | ParserConfigurationException | SAXException exception) {
            throw new IllegalArgumentException("Excel XML 파일을 읽을 수 없습니다.", exception);
        }
    }

    private static int rowIndex(Element element, int fallback) {
        String index = element.getAttributeNS(NS, "Index");
        return index.isEmpty() ? fallback : Integer.parseInt(index);
    }

    private static String cellValue(Element row, int targetColumn) {
        int column = 0;
        for (var node = row.getFirstChild(); node != null; node = node.getNextSibling()) {
            if (node instanceof Element cell && NS.equals(cell.getNamespaceURI())
                    && "Cell".equals(cell.getLocalName())) {
                column = rowIndex(cell, column + 1);
                if (column == targetColumn) {
                    var data = cell.getElementsByTagNameNS(NS, "Data").item(0);
                    return data == null ? "" : data.getTextContent();
                }
                if (column > targetColumn) {
                    break;
                }
            }
        }
        return "";
    }
}
