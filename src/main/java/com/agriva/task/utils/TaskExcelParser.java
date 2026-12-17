package com.agriva.task.utils;

import com.agriva.personnel.models.entity.Personnel;
import com.agriva.personnel.repository.PersonnelRepository;
import com.agriva.shared.exception.ExcelProcessingException;
import com.agriva.shared.utils.ExcelCellReader;
import com.agriva.task.model.dto.requests.TaskCreateRequest;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.poi.ss.usermodel.*;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.springframework.stereotype.Component;

import java.io.InputStream;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Component
@RequiredArgsConstructor
@Slf4j
public class TaskExcelParser {

    private static final int HEADER_ROW = 0;

    private final PersonnelRepository personnelRepo;
    private final TaskHelper helper;

    public List<ParsedRow> parse(InputStream in, UUID farmId) {
        List<ParsedRow> rows = new ArrayList<>();
        DataFormatter fmt = new DataFormatter();

        // Staff-only, non-owner, non-admin (Stage 3 + Stage 8).
        Map<String, Personnel> byEmail = new HashMap<>();
        for (Personnel p : personnelRepo.findAllStaffByFarmIdLive(farmId)) {
            if (Boolean.TRUE.equals(p.getIsFarmOwner())) continue;
            if (helper.isAdminPersonnel(p)) continue;
            if (p.getEmail() != null) byEmail.put(p.getEmail().toLowerCase(), p);
        }

        try (Workbook wb = new XSSFWorkbook(in)) {
            Sheet sheet = wb.getSheetAt(0);
            Row header = sheet.getRow(HEADER_ROW);
            if (header == null) throw new ExcelProcessingException("Excel sheet is empty");

            Map<String, Integer> colMap = new HashMap<>();
            for (Cell c : header) {
                String h = fmt.formatCellValue(c).trim().toLowerCase();
                if (!h.isEmpty()) colMap.put(h, c.getColumnIndex());
            }
            if (!colMap.containsKey("personnel_email")
                    || !colMap.containsKey("title")
                    || !colMap.containsKey("deadline")) {
                throw new ExcelProcessingException(
                        "Required headers: personnel_email, title, deadline. Found: "
                                + colMap.keySet());
            }

            for (int r = HEADER_ROW + 1; r <= sheet.getLastRowNum(); r++) {
                Row row = sheet.getRow(r);
                if (row == null || ExcelCellReader.isEmptyRow(row, header.getLastCellNum()))
                    continue;
                int rowNum = r + 1;
                try {
                    TaskCreateRequest req = new TaskCreateRequest();
                    String email = ExcelCellReader.readString(
                            getCell(row, colMap, "personnel_email"));
                    if (email == null || email.isBlank())
                        throw new ExcelProcessingException("personnel_email is required");
                    Personnel p = byEmail.get(email.trim().toLowerCase());
                    if (p == null)
                        throw new ExcelProcessingException("Personnel not found: " + email);
                    req.setPersonnelId(p.getId());
                    req.setTitle(ExcelCellReader.readString(
                            getCell(row, colMap, "title")));
                    req.setDescription(ExcelCellReader.readString(
                            getCell(row, colMap, "description")));
                    req.setDeadline(ExcelCellReader.readDate(
                            getCell(row, colMap, "deadline"), "Deadline"));
                    String hr = ExcelCellReader.readString(
                            getCell(row, colMap, "expected_hours"));
                    if (hr != null && !hr.isBlank()) req.setExpectedHours(Integer.parseInt(hr));
                    rows.add(new ParsedRow(rowNum, req, null));
                } catch (Exception ex) {
                    rows.add(new ParsedRow(rowNum, null, ex.getMessage()));
                }
            }
        } catch (ExcelProcessingException e) {
            throw e;
        } catch (Exception e) {
            throw new ExcelProcessingException("Failed to parse Excel: " + e.getMessage(), e);
        }
        return rows;
    }

    private Cell getCell(Row row, Map<String, Integer> colMap, String key) {
        Integer idx = colMap.get(key);
        return idx == null ? null : row.getCell(idx);
    }

    public record ParsedRow(int rowNumber, TaskCreateRequest request, String error) {
        public boolean isError() { return error != null; }
    }
}