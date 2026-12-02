package com.skr1l.planning.excel;

import com.skr1l.planning.exception.InvalidOrderFileException;
import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.CellType;
import org.apache.poi.ss.usermodel.DataFormatter;
import org.apache.poi.ss.usermodel.DateUtil;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.ss.usermodel.WorkbookFactory;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.io.InputStream;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * Reads the order file: first sheet, first row is a header, then one order line per row with columns
 * order number | SKU | product name | quantity | date of need.
 * Quantity and date may be typed as numbers/dates or as text (yyyy-MM-dd or dd.MM.yyyy).
 * Empty rows are skipped; every invalid row is reported, not just the first one.
 */
@Component
public class ExcelOrderReader {

  private static final int ORDER_NUMBER = 0;
  private static final int SKU = 1;
  private static final int NAME = 2;
  private static final int QUANTITY = 3;
  private static final int DATE = 4;

  private static final List<DateTimeFormatter> DATE_FORMATS = List.of(
    DateTimeFormatter.ISO_LOCAL_DATE,
    DateTimeFormatter.ofPattern("dd.MM.yyyy"));

  private final DataFormatter formatter = new DataFormatter();

  public List<OrderLine> read(InputStream input) {
    List<OrderLine> lines = new ArrayList<>();
    List<String> errors = new ArrayList<>();

    try (Workbook workbook = WorkbookFactory.create(input)) {
      if (workbook.getNumberOfSheets() == 0) {
        throw new InvalidOrderFileException(List.of("The file has no sheets"));
      }

      Sheet sheet = workbook.getSheetAt(0);

      for (int i = sheet.getFirstRowNum() + 1; i <= sheet.getLastRowNum(); i++) {
        Row row = sheet.getRow(i);

        if (row == null || isBlank(row)) {
          continue;
        }

        parse(row, errors).ifPresent(lines::add);
      }
    } catch (IOException | RuntimeException exception) {
      if (exception instanceof InvalidOrderFileException invalid) {
        throw invalid;
      }
      throw new InvalidOrderFileException(List.of("The file is not a readable Excel workbook (.xlsx or .xls)"));
    }

    if (!errors.isEmpty()) {
      throw new InvalidOrderFileException(errors);
    }
    if (lines.isEmpty()) {
      throw new InvalidOrderFileException(List.of("The file contains no order lines"));
    }

    return lines;
  }

  private Optional<OrderLine> parse(Row row, List<String> errors) {
    int rowNumber = row.getRowNum() + 1;
    int errorsBefore = errors.size();

    String orderNumber = text(row.getCell(ORDER_NUMBER));
    String sku = text(row.getCell(SKU));
    String name = text(row.getCell(NAME));

    if (sku.isEmpty()) {
      errors.add("Row " + rowNumber + ": SKU is empty");
    }

    Integer quantity = quantity(row.getCell(QUANTITY));
    if (quantity == null || quantity <= 0) {
      errors.add("Row " + rowNumber + ": quantity must be a positive whole number");
    }

    LocalDate date = date(row.getCell(DATE));
    if (date == null) {
      errors.add("Row " + rowNumber + ": date of need must be a date (yyyy-MM-dd or dd.MM.yyyy)");
    }

    if (errors.size() > errorsBefore) {
      return Optional.empty();
    }

    return Optional.of(new OrderLine(rowNumber, orderNumber, sku, name, quantity, date));
  }

  private Integer quantity(Cell cell) {
    if (cell == null) {
      return null;
    }

    if (cell.getCellType() == CellType.NUMERIC
      || (cell.getCellType() == CellType.FORMULA && cell.getCachedFormulaResultType() == CellType.NUMERIC)) {

      double value = cell.getNumericCellValue();
      return value == Math.rint(value) && Math.abs(value) <= Integer.MAX_VALUE ? (int) value : null;
    }

    try {
      return Integer.parseInt(text(cell));
    } catch (NumberFormatException exception) {
      return null;
    }
  }

  private LocalDate date(Cell cell) {
    if (cell == null) {
      return null;
    }

    if (cell.getCellType() == CellType.NUMERIC || (cell.getCellType() == CellType.FORMULA
      && cell.getCachedFormulaResultType() == CellType.NUMERIC)) {

      return DateUtil.isCellDateFormatted(cell)
        ? cell.getLocalDateTimeCellValue().toLocalDate()
        : null;
    }

    String value = text(cell);
    for (DateTimeFormatter format : DATE_FORMATS) {
      try {
        return LocalDate.parse(value, format);
      } catch (DateTimeParseException ignored) {
        // try the next format
      }
    }
    return null;
  }

  private String text(Cell cell) {
    return cell == null ? "" : formatter.formatCellValue(cell).trim();
  }

  private boolean isBlank(Row row) {
    for (int column = ORDER_NUMBER; column <= DATE; column++) {
      if (!text(row.getCell(column)).isEmpty()) {
        return false;
      }
    }
    return true;
  }
}
