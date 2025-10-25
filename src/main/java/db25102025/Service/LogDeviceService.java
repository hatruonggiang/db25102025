package db25102025.Service;

import org.apache.commons.csv.*;
import org.apache.poi.ss.usermodel.*;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Service;
import db25102025.Model.LogDevice;
import db25102025.Repository.LogDeviceRepository;

import javax.swing.*;
import java.awt.*;
import java.io.*;
import java.time.*;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.List;

@Service
public class LogDeviceService {
    private final LogDeviceRepository repo;

    @Value("${app.device.macHc}")
    private String defaultMacHc;

    @Value("${app.import.enabled:true}")
    private boolean importEnabled;

    public LogDeviceService(LogDeviceRepository repo) {
        this.repo = repo;
    }

    /**
     * Lắng nghe sự kiện ApplicationReady - chạy SAU KHI server đã khởi động hoàn toàn
     */
    @EventListener(ApplicationReadyEvent.class)
    public void onApplicationReady() {
        // Chạy trong thread riêng để không block server
        new Thread(() -> {
            try {
                // Delay nhỏ để đảm bảo console log đã in xong
                Thread.sleep(500);
                showFileChooserAndImport();
            } catch (Exception e) {
                System.err.println("Lỗi khi hiển thị hộp thoại: " + e.getMessage());
                e.printStackTrace();
            }
        }, "FileImportThread").start();
    }

    /**
     * Hiển thị hộp thoại chọn file và xử lý import
     */
    private void showFileChooserAndImport() {
        try {
            // Áp dụng System Look & Feel
            UIManager.setLookAndFeel(UIManager.getSystemLookAndFeelClassName());
        } catch (Exception e) {
            System.err.println("Không thể set Look & Feel: " + e.getMessage());
        }

        JFileChooser chooser = new JFileChooser();
        chooser.setDialogTitle("Chọn file để import vào MongoDB");
        chooser.setFileSelectionMode(JFileChooser.FILES_ONLY);
        chooser.setCurrentDirectory(new File(System.getProperty("user.home")));

        // File filter
        chooser.setFileFilter(new javax.swing.filechooser.FileFilter() {
            @Override
            public boolean accept(File f) {
                if (f.isDirectory()) return true;
                String name = f.getName().toLowerCase();
                return name.endsWith(".csv") || name.endsWith(".xlsx") || name.endsWith(".xls");
            }

            @Override
            public String getDescription() {
                return "CSV & Excel Files (*.csv, *.xlsx, *.xls)";
            }
        });

        int result = chooser.showOpenDialog(null);

        if (result == JFileChooser.APPROVE_OPTION) {
            File selectedFile = chooser.getSelectedFile();
            processFile(selectedFile);
        } else {
            System.out.println("❌ Không chọn file nào. Bỏ qua import.");
        }
    }

    /**
     * Xử lý file được chọn
     */
    private void processFile(File file) {
        System.out.println("\n📁 File được chọn: " + file.getAbsolutePath());
        System.out.println("📊 Kích thước: " + (file.length() / 1024) + " KB");
        System.out.println("⏳ Đang xử lý...\n");

        try {
            String fileName = file.getName().toLowerCase();
            long startTime = System.currentTimeMillis();

            if (fileName.endsWith(".csv")) {
                uploadCsv(file);
            } else if (fileName.endsWith(".xlsx") || fileName.endsWith(".xls")) {
                uploadExcel(file);
            } else {
                throw new IllegalArgumentException("Định dạng file không được hỗ trợ: " + fileName);
            }

            long duration = System.currentTimeMillis() - startTime;
            
            String successMsg = String.format(
                "✅ Import thành công!\n\nFile: %s\nThời gian: %d ms",
                file.getName(), duration
            );

            JOptionPane.showMessageDialog(
                null,
                successMsg,
                "Thành công",
                JOptionPane.INFORMATION_MESSAGE
            );

            System.out.println("✅ Import hoàn tất trong " + duration + " ms\n");

        } catch (Exception e) {
            String errorMsg = "Lỗi khi import file:\n" + e.getMessage();
            
            JOptionPane.showMessageDialog(
                null,
                errorMsg,
                "Lỗi Import",
                JOptionPane.ERROR_MESSAGE
            );

            System.err.println("❌ " + errorMsg);
            e.printStackTrace();
        }
    }

    /**
     * Upload file CSV
     */
    public void uploadCsv(File file) throws IOException {
        try (Reader reader = new FileReader(file)) {
            Iterable<CSVRecord> records = CSVFormat.DEFAULT
                    .withFirstRecordAsHeader()
                    .withTrim()
                    .parse(reader);

            List<LogDevice> list = new ArrayList<>();
            DateTimeFormatter formatter = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

            int rowNum = 0;
            for (CSVRecord r : records) {
                rowNum++;
                try {
                    LogDevice d = new LogDevice();
                    d.setSerial(r.get("Serial"));
                    d.setDeviceCode("none");  // Set cố định
                    d.setCmd("hcReportTestLight");
                    d.setType(1);
                    d.setStatusTestCase(Integer.parseInt(r.get("Status")));
                    d.setRqi(extractRqi(r.get("Message")));
                    d.setLog(r.get("Message"));
                    d.setErrorCodes(extractErrorCodes(d.getLog()));
                    d.setMacHc(defaultMacHc);

                    LocalDateTime ldt = LocalDateTime.parse(r.get("Time"), formatter);
                    Instant time = ldt.atZone(ZoneId.systemDefault()).toInstant();
                    d.setCreatedTime(time);
                    d.setUpdatedTime(time);

                    list.add(d);
                } catch (Exception e) {
                    System.err.println("⚠️  Lỗi tại dòng " + rowNum + ": " + e.getMessage());
                }
            }

            if (!list.isEmpty()) {
                repo.saveAll(list);
                System.out.println("💾 Đã lưu " + list.size() + " bản ghi vào MongoDB");
            } else {
                System.out.println("⚠️  Không có dữ liệu hợp lệ để lưu");
            }
        }
    }

    /**
     * Upload file Excel
     */
    public void uploadExcel(File file) throws IOException {
        try (FileInputStream fis = new FileInputStream(file);
             Workbook workbook = WorkbookFactory.create(fis)) {

            Sheet sheet = workbook.getSheetAt(0);
            List<LogDevice> list = new ArrayList<>();
            DateTimeFormatter formatter = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

            // Bỏ qua header row (row 0)
            for (int i = 1; i <= sheet.getLastRowNum(); i++) {
                Row row = sheet.getRow(i);
                if (row == null) continue;

                try {
                    LogDevice d = new LogDevice();
                    d.setSerial(getCellValue(row.getCell(0)));        // Column A: Serial
                    d.setDeviceCode("none");                          // Set cố định
                    d.setLog(getCellValue(row.getCell(2)));           // Column C: Message
                    
                    String timeStr = getCellValue(row.getCell(3));    // Column D: Time
                    d.setStatusTestCase(Integer.parseInt(getCellValue(row.getCell(4)))); // Column E: Status
                    
                    d.setCmd("hcReportTestLight");
                    d.setType(1);
                    d.setRqi(extractRqi(d.getLog()));
                    d.setErrorCodes(extractErrorCodes(d.getLog()));
                    d.setMacHc(defaultMacHc);

                    LocalDateTime ldt = LocalDateTime.parse(timeStr, formatter);
                    Instant time = ldt.atZone(ZoneId.systemDefault()).toInstant();
                    d.setCreatedTime(time);
                    d.setUpdatedTime(time);

                    list.add(d);
                } catch (Exception e) {
                    System.err.println("⚠️  Lỗi tại dòng " + (i + 1) + ": " + e.getMessage());
                    // In ra để debug
                    if (row != null) {
                        System.err.println("   Dữ liệu dòng: " + 
                            getCellValue(row.getCell(0)) + " | " + 
                            getCellValue(row.getCell(1)) + " | " + 
                            getCellValue(row.getCell(2)) + " | " + 
                            getCellValue(row.getCell(3)) + " | " + 
                            getCellValue(row.getCell(4)));
                    }
                }
            }

            if (!list.isEmpty()) {
                repo.saveAll(list);
                System.out.println("💾 Đã lưu " + list.size() + " bản ghi vào MongoDB");
            } else {
                System.out.println("⚠️  Không có dữ liệu hợp lệ để lưu");
            }
        }
    }

    /**
     * Lấy giá trị cell từ Excel
     */
    private String getCellValue(Cell cell) {
        if (cell == null) return "";

        switch (cell.getCellType()) {
            case STRING:
                return cell.getStringCellValue().trim();
            case NUMERIC:
                if (DateUtil.isCellDateFormatted(cell)) {
                    return cell.getLocalDateTimeCellValue()
                            .format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss"));
                }
                // Trả về số nguyên nếu không có phần thập phân
                double numValue = cell.getNumericCellValue();
                if (numValue == Math.floor(numValue)) {
                    return String.valueOf((long) numValue);
                }
                return String.valueOf(numValue);
            case BOOLEAN:
                return String.valueOf(cell.getBooleanCellValue());
            case FORMULA:
                return cell.getCellFormula();
            default:
                return "";
        }
    }

    /**
     * Trích xuất RQI từ message
     */
    private String extractRqi(String message) {
        if (message == null || message.isEmpty()) return null;
        
        try {
            int start = message.indexOf("\"rqi\":\"");
            if (start == -1) return null;
            
            start += 7; // Độ dài của "rqi":"
            int end = message.indexOf("\"", start);
            
            if (end > start) {
                return message.substring(start, end);
            }
        } catch (Exception e) {
            System.err.println("Lỗi khi extract RQI: " + e.getMessage());
        }
        return null;
    }

    /**
     * Trích xuất errorCodes từ message JSON
     * Tìm mảng "errors" trong JSON và parse thành List<String>
     */
    private List<String> extractErrorCodes(String message) {
        List<String> errors = new ArrayList<>();
        if (message == null || message.isEmpty()) return errors;
        
        try {
            // Tìm vị trí của "errors":[...]
            int errorsStart = message.indexOf("\"errors\":[");
            if (errorsStart == -1) return errors;
            
            // Tìm dấu [ và ] bao quanh mảng errors
            int arrayStart = message.indexOf("[", errorsStart);
            int arrayEnd = message.indexOf("]", arrayStart);
            
            if (arrayStart != -1 && arrayEnd != -1 && arrayEnd > arrayStart) {
                String errorsArray = message.substring(arrayStart + 1, arrayEnd).trim();
                
                // Nếu mảng rỗng thì return
                if (errorsArray.isEmpty()) return errors;
                
                // Parse các phần tử (giả sử là string hoặc số)
                // Xử lý cả trường hợp có quotes và không có quotes
                String[] items = errorsArray.split(",");
                for (String item : items) {
                    String trimmed = item.trim();
                    // Loại bỏ quotes nếu có
                    if (trimmed.startsWith("\"") && trimmed.endsWith("\"")) {
                        trimmed = trimmed.substring(1, trimmed.length() - 1);
                    }
                    if (!trimmed.isEmpty()) {
                        errors.add(trimmed);
                    }
                }
            }
        } catch (Exception e) {
            System.err.println("Lỗi khi extract errorCodes: " + e.getMessage());
        }
        
        return errors;
    }
}