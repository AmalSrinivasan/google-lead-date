package com.inetz.googlesheetleadsync.utils;

import com.inetz.googlesheetleadsync.model.LeadModel;
import com.inetz.googlesheetleadsync.service.LeadService.ExcelLeadRow;
import org.apache.poi.ooxml.POIXMLException;
import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.CellType;
import org.apache.poi.ss.usermodel.DataFormatter;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.util.NumberToTextConverter;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.springframework.http.HttpStatus;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

import java.io.IOException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.zip.ZipInputStream;

public final class LeadExcelReader {

    private static final Set<String> COLUMNS =
        Set.of("name", "phone", "email", "domain", "programtype", "duration", "leadsource", "leadid", "remarks");

    private LeadExcelReader() {}

    public static List<ExcelLeadRow> read(MultipartFile file) {
        String filename = file.getOriginalFilename();
        if (file.isEmpty() || filename == null || !filename.toLowerCase(Locale.ROOT).endsWith(".xlsx")) {
            throw badRequest("Upload a non-empty .xlsx file");
        }
        try {
            validateArchive(file);
            try (var input = file.getInputStream(); var workbook = new XSSFWorkbook(input)) {
                if (workbook.getNumberOfSheets() == 0) {
                    throw badRequest("The workbook has no sheets");
                }
                var sheet = workbook.getSheetAt(0);
                var formatter = new DataFormatter(Locale.ROOT);
                formatter.setUseCachedValuesForFormulaCells(true);
                var headers = headers(sheet.getRow(0), formatter);
                var rows = new ArrayList<ExcelLeadRow>();
                for (Row row : sheet) {
                    if (row.getRowNum() == 0) continue;
                    Map<String, String> values = new HashMap<>();
                    headers.forEach((name, index) -> {
                        String value = cellText(row.getCell(index), name, formatter);
                        if (!value.isBlank()) values.put(name, value);
                    });
                    if (!values.isEmpty()) {
                        rows.add(new ExcelLeadRow(row.getRowNum() + 1, toLead(values), values.get("remarks")));
                    }
                }
                if (rows.isEmpty()) throw badRequest("The first sheet has no lead rows");
                return rows;
            }
        } catch (IOException | IllegalArgumentException | POIXMLException ex) {
            throw badRequest("Unable to read the .xlsx workbook");
        }
    }

    private static Map<String, Integer> headers(Row row, DataFormatter formatter) {
        Map<String, Integer> columns = new HashMap<>();
        if (row != null) {
            for (Cell cell : row) {
                String name = formatter.formatCellValue(cell).toLowerCase(Locale.ROOT)
                    .replaceAll("[\\s_-]+", "");
                if (COLUMNS.contains(name) && columns.putIfAbsent(name, cell.getColumnIndex()) != null) {
                    throw badRequest("Duplicate Excel column: " + name);
                }
            }
        }
        if (!columns.containsKey("name") || !columns.containsKey("phone")) {
            throw badRequest("Row 1 must contain Name and Phone columns");
        }
        return columns;
    }

    private static String cellText(Cell cell, String column, DataFormatter formatter) {
        if (cell == null) return "";
        CellType type = cell.getCellType() == CellType.FORMULA
            ? cell.getCachedFormulaResultType() : cell.getCellType();
        if ("phone".equals(column) && type == CellType.NUMERIC) {
            double number = cell.getNumericCellValue();
            return number == Math.rint(number) ? NumberToTextConverter.toText(number) : "Invalid phone";
        }
        return formatter.formatCellValue(cell).strip();
    }

    private static LeadModel toLead(Map<String, String> values) {
        var lead = new LeadModel();
        lead.setName(values.get("name"));
        lead.setPhone(values.get("phone"));
        lead.setEmail(values.get("email"));
        lead.setDomain(values.get("domain"));
        lead.setProgramType(values.get("programtype"));
        lead.setDuration(values.get("duration"));
        lead.setLeadSource(values.get("leadsource"));
        lead.setLeadId(values.get("leadid"));
        return lead;
    }

    private static void validateArchive(MultipartFile file) throws IOException {
        // Reject duplicate package names before parsing with POI 5.2.5.
        Set<String> entries = new HashSet<>();
        byte[] buffer = new byte[8192];
        long expandedSize = 0;
        try (var input = new ZipInputStream(file.getInputStream())) {
            for (var entry = input.getNextEntry(); entry != null; entry = input.getNextEntry()) {
                if (!entries.add(entry.getName().toLowerCase(Locale.ROOT))) {
                    throw badRequest("The workbook contains duplicate package entries");
                }
                for (int read = input.read(buffer); read != -1; read = input.read(buffer)) {
                    expandedSize += read;
                    if (expandedSize > 64L * 1024 * 1024) {
                        throw badRequest("The expanded workbook is too large");
                    }
                }
            }
        }
    }

    private static ResponseStatusException badRequest(String message) {
        return new ResponseStatusException(HttpStatus.BAD_REQUEST, message);
    }
}
