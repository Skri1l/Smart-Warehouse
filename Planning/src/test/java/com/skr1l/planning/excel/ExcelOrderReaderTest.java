package com.skr1l.planning.excel;

import com.skr1l.planning.exception.InvalidOrderFileException;
import org.apache.poi.ss.usermodel.CellStyle;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.junit.jupiter.api.Test;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.time.LocalDate;
import java.util.List;
import java.util.function.Consumer;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class ExcelOrderReaderTest {

  private final ExcelOrderReader reader = new ExcelOrderReader();

  @Test
  void readsTextAndNativeExcelCellsAndSkipsEmptyRows() throws IOException {
    byte[] file = workbook(sheet -> {
      text(sheet.createRow(1), "B-17", "COLA", "Coca-Cola", "100", "2026-12-10");

      Row native_ = sheet.createRow(3); // row 2 (index) left empty on purpose
      native_.createCell(0).setCellValue("B-18");
      native_.createCell(1).setCellValue("FANTA");
      native_.createCell(2).setCellValue("Fanta");
      native_.createCell(3).setCellValue(12);
      CellStyle dateStyle = sheet.getWorkbook().createCellStyle();
      dateStyle.setDataFormat(sheet.getWorkbook().getCreationHelper().createDataFormat().getFormat("dd.mm.yyyy"));
      native_.createCell(4).setCellValue(LocalDate.of(2026, 12, 11));
      native_.getCell(4).setCellStyle(dateStyle);

      text(sheet.createRow(4), "B-19", "SPRITE", "Sprite", "5", "12.12.2026");
    });

    List<OrderLine> lines = reader.read(new ByteArrayInputStream(file));

    assertEquals(List.of(
      new OrderLine(2, "B-17", "COLA", "Coca-Cola", 100, LocalDate.of(2026, 12, 10)),
      new OrderLine(4, "B-18", "FANTA", "Fanta", 12, LocalDate.of(2026, 12, 11)),
      new OrderLine(5, "B-19", "SPRITE", "Sprite", 5, LocalDate.of(2026, 12, 12))), lines);
  }

  @Test
  void reportsEveryInvalidRow() throws IOException {
    byte[] file = workbook(sheet -> {
      text(sheet.createRow(1), "B-1", "", "No SKU", "1", "2026-12-10");
      text(sheet.createRow(2), "B-2", "COLA", "Cola", "-3", "2026-12-10");
      text(sheet.createRow(3), "B-3", "COLA", "Cola", "2.5", "tomorrow");
    });

    InvalidOrderFileException exception = assertThrows(InvalidOrderFileException.class,
      () -> reader.read(new ByteArrayInputStream(file)));

    assertEquals(List.of(
      "Row 2: SKU is empty",
      "Row 3: quantity must be a positive whole number",
      "Row 4: quantity must be a positive whole number",
      "Row 4: date of need must be a date (yyyy-MM-dd or dd.MM.yyyy)"), exception.getErrors());
  }

  @Test
  void rejectsFilesThatAreNotWorkbooksOrHaveNoLines() throws IOException {
    assertThrows(InvalidOrderFileException.class,
      () -> reader.read(new ByteArrayInputStream("not excel".getBytes())));

    byte[] headerOnly = workbook(sheet -> { });
    assertThrows(InvalidOrderFileException.class, () -> reader.read(new ByteArrayInputStream(headerOnly)));
  }

  private static void text(Row row, String... values) {
    for (int i = 0; i < values.length; i++) {
      row.createCell(i).setCellValue(values[i]);
    }
  }

  private static byte[] workbook(Consumer<Sheet> content) throws IOException {
    try (XSSFWorkbook workbook = new XSSFWorkbook(); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
      Sheet sheet = workbook.createSheet("Orders");
      text(sheet.createRow(0), "Order", "SKU", "Name", "Quantity", "Date");
      content.accept(sheet);
      workbook.write(out);
      return out.toByteArray();
    }
  }

  @Test
  void readsCalculatedCellsAndSkipsBlankRows() throws IOException {
    byte[] file = workbook(sheet -> {
      text(sheet.createRow(1), "", " ", "", "", "");

      Row row = sheet.createRow(2);
      text(row, "B-1", "COLA", "Cola");
      row.createCell(3).setCellFormula("10*2");
      row.createCell(4).setCellFormula("DATE(2026,12,10)");
      CellStyle dateStyle = sheet.getWorkbook().createCellStyle();
      dateStyle.setDataFormat(sheet.getWorkbook().getCreationHelper().createDataFormat().getFormat("dd.mm.yyyy"));
      row.getCell(4).setCellStyle(dateStyle);
      sheet.getWorkbook().getCreationHelper().createFormulaEvaluator().evaluateAll();
    });

    assertEquals(List.of(new OrderLine(3, "B-1", "COLA", "Cola", 20, LocalDate.of(2026, 12, 10))),
      reader.read(new ByteArrayInputStream(file)));
  }

  @Test
  void reportsMissingAndUnusableCells() throws IOException {
    byte[] file = workbook(sheet -> {
      text(sheet.createRow(1), "B-1", "COLA");

      Row fraction = sheet.createRow(2);
      text(fraction, "B-2", "COLA", "Cola");
      fraction.createCell(3).setCellValue(2.5);
      fraction.createCell(4).setCellValue(46000);

      Row tooLarge = sheet.createRow(3);
      text(tooLarge, "B-3", "COLA", "Cola");
      tooLarge.createCell(3).setCellValue(3_000_000_000d);
      tooLarge.createCell(4).setCellFormula("\"text\"");

      Row textFormula = sheet.createRow(4);
      text(textFormula, "B-4", "COLA", "Cola");
      textFormula.createCell(3).setCellFormula("\"text\"");
      textFormula.createCell(4).setCellValue("2026-12-10");
      sheet.getWorkbook().getCreationHelper().createFormulaEvaluator().evaluateAll();
    });

    InvalidOrderFileException exception = assertThrows(InvalidOrderFileException.class,
      () -> reader.read(new ByteArrayInputStream(file)));

    assertEquals(List.of(
      "Row 2: quantity must be a positive whole number",
      "Row 2: date of need must be a date (yyyy-MM-dd or dd.MM.yyyy)",
      "Row 3: quantity must be a positive whole number",
      "Row 3: date of need must be a date (yyyy-MM-dd or dd.MM.yyyy)",
      "Row 4: quantity must be a positive whole number",
      "Row 4: date of need must be a date (yyyy-MM-dd or dd.MM.yyyy)",
      "Row 5: quantity must be a positive whole number"), exception.getErrors());
  }
}
