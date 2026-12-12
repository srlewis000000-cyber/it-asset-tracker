package com.slewis.assettracker.report;

import com.slewis.assettracker.dao.AssetDao;
import com.slewis.assettracker.dao.TicketDao;
import com.slewis.assettracker.model.Asset;
import com.slewis.assettracker.model.AssetStatus;
import com.slewis.assettracker.model.CloseTimeStat;
import com.slewis.assettracker.model.Priority;
import com.slewis.assettracker.service.AssetService;

import java.time.LocalDate;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** Builds the management reports. Each method returns a Report that can be printed or exported. */
public class ReportService {
    private final AssetService assetService;
    private final AssetDao assets;
    private final TicketDao tickets;

    public ReportService(AssetService assetService, AssetDao assets, TicketDao tickets) {
        this.assetService = assetService;
        this.assets = assets;
        this.tickets = tickets;
    }

    public Report assetsByStatus() {
        Report report = new Report("Assets by status", "Status", "Count");
        int total = 0;
        for (Map.Entry<AssetStatus, Integer> e : assets.countByStatus().entrySet()) {
            report.addRow(e.getKey(), e.getValue());
            total += e.getValue();
        }
        return report.addRow("TOTAL", total);
    }

    public Report openTicketsByPriority() {
        Report report = new Report("Open tickets by priority", "Priority", "Open");
        Map<Priority, Integer> counts = tickets.countOpenByPriority();
        int total = 0;
        for (Priority p : List.of(Priority.CRITICAL, Priority.HIGH, Priority.MEDIUM, Priority.LOW)) {
            report.addRow(p, counts.get(p));
            total += counts.get(p);
        }
        return report.addRow("TOTAL", total);
    }

    public Report averageTimeToClose() {
        Report report = new Report("Average time to close", "Priority", "Closed", "Avg hours", "Avg days");
        int closed = 0;
        double totalHours = 0;
        for (CloseTimeStat s : tickets.averageCloseTimeByPriority()) {
            report.addRow(s.priority(), s.closedCount(), oneDecimal(s.averageHours()),
                    oneDecimal(s.averageHours() / 24));
            closed += s.closedCount();
            totalHours += s.averageHours() * s.closedCount();
        }
        if (closed == 0) {
            return report.addRow("ALL", 0, "-", "-");
        }
        double overall = totalHours / closed; // weighted by ticket count, not an average of averages
        return report.addRow("ALL", closed, oneDecimal(overall), oneDecimal(overall / 24));
    }

    public Report warrantiesExpiring(int days) {
        LocalDate today = assetService.today();
        Report report = new Report("Warranties expiring in the next " + days + " days",
                "Tag", "Type", "Make/Model", "Status", "Warranty end", "Days left");
        for (Asset a : assetService.warrantiesExpiringWithin(days)) {
            report.addRow(a.getTag(), a.getType(), a.getDescription(), a.getStatus(), a.getWarrantyEnd(),
                    a.warrantyDaysLeft(today));
        }
        return report;
    }

    private static String oneDecimal(double value) {
        return String.format(Locale.US, "%.1f", value);
    }
}
