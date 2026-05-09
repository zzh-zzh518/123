package com.example.voicerecorder;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.OutputStream;
import org.apache.poi.ss.usermodel.BorderStyle;
import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.CellStyle;
import org.apache.poi.ss.usermodel.CellType;
import org.apache.poi.ss.usermodel.DataFormat;
import org.apache.poi.ss.usermodel.Font;
import org.apache.poi.ss.usermodel.HorizontalAlignment;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.VerticalAlignment;
import org.apache.poi.ss.util.CellRangeAddress;
import org.apache.poi.xssf.usermodel.XSSFSheet;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;

/* JADX INFO: loaded from: classes3.dex */
final class FinalInspectionXlsxExport {
    static final int COL_LAST = 21;
    static final int COL_REMARKS = 21;
    static final int FIRST_DATA_ROW = 7;
    private static final String FORM_ID = "FM-04-077";
    private static final String FORM_REV = "B/1";

    private FinalInspectionXlsxExport() {
    }

    static final class RowData {
        String appearance;
        String capacitance;
        String conclusion;
        String conicity;
        String ellipticity;
        String endCoat;
        String endRough;
        String height1;
        String height2;
        String insulation;
        String outer1;
        String outer2;
        String outer3;
        String outer4;
        String outerCoat;
        String outerRough;
        String parallelism;
        String partNo;
        String remarks = "";
        String verticalDiff;
        String warpage;

        RowData() {
        }
    }

    static void createWorkbookWithFirstDataRow(File file, int documentIndex, RowData data) throws IOException {
        try (XSSFWorkbook wb = new XSSFWorkbook()) {
            XSSFSheet sheet = wb.createSheet("终检检验表");
            Styles styles = new Styles(wb);
            applyFormTemplate(sheet, styles, documentIndex);
            writeDataRow(sheet, styles.dataStyle, 7, data);
            applyMeasuredValueMerge(sheet, styles.measuredPivotStyle);
            applyColumnWidths(sheet);
            applyPrint(sheet);
            try (OutputStream out = new FileOutputStream(file)) {
                wb.write(out);
            }
        }
    }

    static void appendDataRow(File file, RowData data) throws IOException {
        XSSFWorkbook wb;
        try (FileInputStream in = new FileInputStream(file)) {
            wb = new XSSFWorkbook(in);
        }
        try {
            XSSFSheet sheet = wb.getSheetAt(0);
            int nextRow = findNextDataRowIndex(sheet);
            CellStyle dataStyle = dataStyleForDataRows(sheet, wb);
            CellStyle measuredPivotStyle = measuredPivotStyleForSheet(sheet, wb);
            writeDataRow(sheet, dataStyle, nextRow, data);
            applyMeasuredValueMerge(sheet, measuredPivotStyle);
            applyColumnWidths(sheet);
            applyPrint(sheet);
            try (OutputStream out = new FileOutputStream(file)) {
                wb.write(out);
            }
        } finally {
            wb.close();
        }
    }

    static void createEmptyTemplate(File file, int documentIndex) throws IOException {
        try (XSSFWorkbook wb = new XSSFWorkbook()) {
            XSSFSheet sheet = wb.createSheet("终检检验表");
            Styles styles = new Styles(wb);
            applyFormTemplate(sheet, styles, documentIndex);
            applyColumnWidths(sheet);
            applyPrint(sheet);
            try (OutputStream out = new FileOutputStream(file)) {
                wb.write(out);
            }
        }
    }

    private static void applyPrint(XSSFSheet sheet) {
        sheet.getPrintSetup().setLandscape(true);
        sheet.getPrintSetup().setPaperSize((short) 9);
        sheet.setFitToPage(true);
        sheet.getPrintSetup().setFitWidth((short) 1);
        sheet.getPrintSetup().setFitHeight((short) 0);
        int idx = sheet.getWorkbook().getSheetIndex(sheet);
        int lastRow = Math.max(sheet.getLastRowNum(), 0);
        try {
            sheet.getWorkbook().setPrintArea(idx, 0, 21, 0, lastRow);
        } catch (Throwable th) {
        }
    }

    private static void applyColumnWidths(XSSFSheet sheet) {
        sheet.setColumnWidth(0, 2048);
        sheet.setColumnWidth(1, 1024);
        sheet.setColumnWidth(2, 2816);
        sheet.setColumnWidth(3, 2816);
        sheet.setColumnWidth(4, 2816);
        sheet.setColumnWidth(5, 2816);
        for (int c = 6; c <= 20; c++) {
            sheet.setColumnWidth(c, 3072);
        }
        sheet.setColumnWidth(21, 3584);
    }

    private static void applyFormTemplate(XSSFSheet sheet, Styles st, int documentIndex) {
        sheet.addMergedRegion(new CellRangeAddress(0, 0, 0, 21));
        setCell(sheet, 0, 0, "终检检验表", st.titleStyle);
        sheet.getRow(0).setHeightInPoints(28.0f);
        sheet.addMergedRegion(new CellRangeAddress(1, 1, 0, 14));
        sheet.addMergedRegion(new CellRangeAddress(1, 1, 15, 21));
        setCell(sheet, 1, 0, "", st.metaStyle);
        setCell(sheet, 1, 15, "编号：FM-04-077     版本：B/1", st.metaStyleRight);
        sheet.addMergedRegion(new CellRangeAddress(2, 2, 0, 5));
        sheet.addMergedRegion(new CellRangeAddress(2, 2, 6, 14));
        sheet.addMergedRegion(new CellRangeAddress(2, 2, 15, 19));
        sheet.addMergedRegion(new CellRangeAddress(2, 2, 20, 21));
        setCell(sheet, 2, 0, "客户代码：2401", st.metaStyle);
        setCell(sheet, 2, 6, "工件名称：绝缘轴承", st.metaStyle);
        setCell(sheet, 2, 15, "工件图号：NU220EM/P54SOVL01", st.metaStyle);
        setCell(sheet, 2, 20, "工序号：110", st.metaStyle);
        sheet.addMergedRegion(new CellRangeAddress(3, 3, 0, 8));
        sheet.addMergedRegion(new CellRangeAddress(3, 3, 9, 18));
        sheet.addMergedRegion(new CellRangeAddress(3, 3, 19, 21));
        setCell(sheet, 3, 0, "加工通知单号：KAF-XS-202402-07", st.metaStyle);
        setCell(sheet, 3, 9, "工件材料：轴承钢", st.metaStyle);
        setCell(sheet, 3, 19, "数量：20", st.metaStyle);
        for (int c = 0; c <= 21; c++) {
            setCell(sheet, 4, c, "", st.headerStyle);
        }
        sheet.addMergedRegion(new CellRangeAddress(5, 6, 0, 0));
        sheet.addMergedRegion(new CellRangeAddress(5, 6, 1, 1));
        sheet.addMergedRegion(new CellRangeAddress(5, 5, 2, 20));
        sheet.addMergedRegion(new CellRangeAddress(5, 6, 21, 21));
        setCell(sheet, 5, 0, "零件号", st.headerStyle);
        setCell(sheet, 5, 1, "", st.headerStyle);
        setCell(sheet, 5, 2, "检验项目", st.headerStyle);
        setCell(sheet, 5, 21, "备注", st.headerStyle);
        String[] sub = subHeaderLabels();
        for (int i = 0; i < sub.length; i++) {
            setCell(sheet, 6, i + 2, sub[i], st.headerStyle);
        }
        sheet.getRow(5).setHeightInPoints(22.0f);
        sheet.getRow(6).setHeightInPoints(48.0f);
    }

    private static String[] subHeaderLabels() {
        return new String[]{"外径1\n偏差/µm\n(各格-10~0)", "外径2\n偏差/µm", "外径3\n偏差/µm", "外径4\n偏差/µm", "椭圆度\n/µm\n≤3", "圆锥度\n/µm\n≤3", "高度1\n偏差/µm\n(各格-50~-10)", "高度2\n偏差/µm", "平行度\n/µm\n≤5", "翘曲\n/mm\n(实测)", "垂直差\n/mm\n(实测)", "外圆涂层厚度\n/mm\n0.32~0.35", "端面涂层厚度\n/mm\n0.328~0.345", "外圆粗糙度\n/µm\n≤1.0", "端面粗糙度\n/µm\n≤1.0", "绝缘性能\n/GΩ\n(＞1/＝1/＜1)\n仅＞1合格", "电容\n/nF\n<4", "外观", "结论"};
    }

    private static void writeDataRow(XSSFSheet sheet, CellStyle dataStyle, int rowIndex, RowData d) {
        String[] v = {nz(d.partNo), "", nz(d.outer1), nz(d.outer2), nz(d.outer3), nz(d.outer4), nz(d.ellipticity), nz(d.conicity), nz(d.height1), nz(d.height2), nz(d.parallelism), nz(d.warpage), nz(d.verticalDiff), nz(d.outerCoat), nz(d.endCoat), nz(d.outerRough), nz(d.endRough), nz(d.insulation), nz(d.capacitance), nz(d.appearance), simplifyConclusion(nz(d.conclusion)), nz(d.remarks)};
        for (int c = 0; c <= 21; c++) {
            if (c != 1) {
                setCell(sheet, rowIndex, c, v[c], dataStyle);
            }
        }
    }

    private static CellStyle dataStyleForDataRows(XSSFSheet sheet, XSSFWorkbook wb) {
        Cell c;
        Row r = sheet.getRow(7);
        if (r != null && (c = r.getCell(0)) != null) {
            return c.getCellStyle();
        }
        return new Styles(wb).dataStyle;
    }

    private static CellStyle measuredPivotStyleForSheet(XSSFSheet sheet, XSSFWorkbook wb) {
        Cell c;
        Row r = sheet.getRow(7);
        if (r != null && (c = r.getCell(1)) != null) {
            return c.getCellStyle();
        }
        return new Styles(wb).measuredPivotStyle;
    }

    private static int findNextDataRowIndex(XSSFSheet sheet) {
        int lastIdx = sheet.getLastRowNum();
        if (lastIdx < 7) {
            return 7;
        }
        int nextAfter = 7;
        for (int r = 7; r <= lastIdx; r++) {
            Row row = sheet.getRow(r);
            if (row != null && dataRowHasExportableContent(row)) {
                nextAfter = r + 1;
            }
        }
        return Math.max(7, nextAfter);
    }

    private static boolean dataRowHasExportableContent(Row row) {
        Cell cell;
        CellType t;
        for (int c = 0; c <= 21; c++) {
            if (c != 1 && (cell = row.getCell(c)) != null && (t = cell.getCellType()) != CellType.BLANK) {
                if (t == CellType.STRING) {
                    String s = cell.getStringCellValue();
                    if (s != null && !s.trim().isEmpty()) {
                        return true;
                    }
                } else if (t == CellType.NUMERIC || t == CellType.FORMULA || t == CellType.BOOLEAN) {
                    return true;
                }
            }
        }
        return false;
    }

    private static String simplifyConclusion(String raw) {
        if (raw == null || raw.isEmpty()) {
            return "";
        }
        String t = raw.trim();
        if (t.startsWith("结论：")) {
            return t.substring("结论：".length()).trim();
        }
        if (t.startsWith("结论:")) {
            return t.substring("结论:".length()).trim();
        }
        return t;
    }

    private static void applyMeasuredValueMerge(XSSFSheet sheet, CellStyle measuredPivotStyle) {
        int last = sheet.getLastRowNum();
        if (last < 7) {
            return;
        }
        for (int i = sheet.getNumMergedRegions() - 1; i >= 0; i--) {
            CellRangeAddress r = sheet.getMergedRegion(i);
            if (r.getFirstColumn() <= 1 && r.getLastColumn() >= 1 && r.getFirstRow() >= 7) {
                sheet.removeMergedRegion(i);
            }
        }
        if (last > 7) {
            sheet.addMergedRegion(new CellRangeAddress(7, last, 1, 1));
        }
        setCell(sheet, 7, 1, "实测值", measuredPivotStyle);
    }

    private static String nz(String s) {
        return s == null ? "" : s;
    }

    private static void setCell(Sheet sheet, int rowIndex, int colIndex, String text, CellStyle style) {
        Row row = sheet.getRow(rowIndex);
        if (row == null) {
            row = sheet.createRow(rowIndex);
        }
        Cell cell = row.getCell(colIndex);
        if (cell == null) {
            cell = row.createCell(colIndex);
        }
        cell.setCellValue(text);
        cell.setCellStyle(style);
    }

    private static final class Styles {
        final CellStyle dataStyle;
        final CellStyle headerStyle;
        final CellStyle measuredPivotStyle;
        final CellStyle metaStyle;
        final CellStyle metaStyleRight;
        final CellStyle titleStyle;

        Styles(XSSFWorkbook wb) {
            DataFormat df = wb.createDataFormat();
            Font titleFont = wb.createFont();
            titleFont.setBold(true);
            titleFont.setFontHeightInPoints((short) 18);
            this.titleStyle = baseBorder(wb);
            this.titleStyle.setFont(titleFont);
            this.titleStyle.setAlignment(HorizontalAlignment.CENTER);
            Font normal = wb.createFont();
            normal.setFontHeightInPoints((short) 10);
            this.metaStyle = baseBorder(wb);
            this.metaStyle.setFont(normal);
            this.metaStyle.setAlignment(HorizontalAlignment.LEFT);
            this.metaStyleRight = baseBorder(wb);
            this.metaStyleRight.setFont(normal);
            this.metaStyleRight.setAlignment(HorizontalAlignment.RIGHT);
            Font headerFont = wb.createFont();
            headerFont.setFontHeightInPoints((short) 9);
            this.headerStyle = baseBorder(wb);
            this.headerStyle.setFont(headerFont);
            this.headerStyle.setAlignment(HorizontalAlignment.CENTER);
            this.headerStyle.setVerticalAlignment(VerticalAlignment.CENTER);
            this.headerStyle.setWrapText(true);
            this.dataStyle = baseBorder(wb);
            this.dataStyle.setFont(normal);
            this.dataStyle.setAlignment(HorizontalAlignment.CENTER);
            this.dataStyle.setVerticalAlignment(VerticalAlignment.CENTER);
            this.dataStyle.setWrapText(true);
            this.dataStyle.setDataFormat(df.getFormat("@"));
            this.measuredPivotStyle = baseBorder(wb);
            this.measuredPivotStyle.setFont(normal);
            this.measuredPivotStyle.setAlignment(HorizontalAlignment.CENTER);
            this.measuredPivotStyle.setVerticalAlignment(VerticalAlignment.CENTER);
            this.measuredPivotStyle.setWrapText(true);
            this.measuredPivotStyle.setRotation((short) 90);
        }

        private static CellStyle baseBorder(XSSFWorkbook wb) {
            CellStyle s = wb.createCellStyle();
            s.setBorderTop(BorderStyle.THIN);
            s.setBorderBottom(BorderStyle.THIN);
            s.setBorderLeft(BorderStyle.THIN);
            s.setBorderRight(BorderStyle.THIN);
            s.setVerticalAlignment(VerticalAlignment.CENTER);
            return s;
        }
    }
}
