package db25102025.Model;

import org.springframework.data.annotation.Id;
import org.springframework.data.annotation.TypeAlias;
import org.springframework.data.mongodb.core.mapping.Document;

import java.time.Instant;
import java.util.List;

@Document("tbl_log_device")
@TypeAlias("com.example.cloudreport.model.LogDevice")
public class LogDevice {
    @Id
    private String id;
    private String serial;
    private String deviceCode;
    private String macHc;
    private int statusTestCase;
    private int type;
    private String cmd;
    private String rqi;
    private String log;
    private List<String> errorCodes;
    private Instant createdTime;
    private Instant updatedTime;

    // Getters & setters
    public String getId() { return id; }
    public void setId(String id) { this.id = id; }

    public String getSerial() { return serial; }
    public void setSerial(String serial) { this.serial = serial; }

    public String getDeviceCode() { return deviceCode; }
    public void setDeviceCode(String deviceCode) { this.deviceCode = deviceCode; }

    public String getMacHc() { return macHc; }
    public void setMacHc(String macHc) { this.macHc = macHc; }

    public int getStatusTestCase() { return statusTestCase; }
    public void setStatusTestCase(int statusTestCase) { this.statusTestCase = statusTestCase; }

    public int getType() { return type; }
    public void setType(int type) { this.type = type; }

    public String getCmd() { return cmd; }
    public void setCmd(String cmd) { this.cmd = cmd; }

    public String getRqi() { return rqi; }
    public void setRqi(String rqi) { this.rqi = rqi; }

    public String getLog() { return log; }
    public void setLog(String log) { this.log = log; }

    public List<String> getErrorCodes() { return errorCodes; }
    public void setErrorCodes(List<String> errorCodes) { this.errorCodes = errorCodes; }

    public Instant getCreatedTime() { return createdTime; }
    public void setCreatedTime(Instant createdTime) { this.createdTime = createdTime; }

    public Instant getUpdatedTime() { return updatedTime; }
    public void setUpdatedTime(Instant updatedTime) { this.updatedTime = updatedTime; }
}
