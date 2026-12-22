package com.carerelay.util;

import com.carerelay.model.AuditEvent;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

public final class CsvExporter {
    public static final String FICTIONAL_NOTICE_COMMENT =
            "# CareRelay Coordination History Export — DEMO DATA / FICTIONAL RECORDS ONLY (Not clinical advice or production health records)";

    private CsvExporter() {
    }

    public static String toAuditCsv(List<AuditEvent> events) {
        StringBuilder sb = new StringBuilder();
        sb.append(FICTIONAL_NOTICE_COMMENT).append("\n");
        sb.append("event_id,timestamp,person_name,actor_name,actor_role,event_type,action,source_record_type,source_record_id,before_ref,after_ref,summary,source_system,data_classification\n");
        for (AuditEvent e : events) {
            sb.append(escape(e.id())).append(",")
              .append(escape(e.createdAt())).append(",")
              .append(escape(e.personName())).append(",")
              .append(escape(e.actorName())).append(",")
              .append(escape(e.actorRole() == null ? "" : e.actorRole().getDisplayName())).append(",")
              .append(escape(e.eventType())).append(",")
              .append(escape(e.action())).append(",")
              .append(escape(e.sourceRecordType())).append(",")
              .append(escape(e.sourceRecordId())).append(",")
              .append(escape(e.beforeRef())).append(",")
              .append(escape(e.afterRef())).append(",")
              .append(escape(e.summary())).append(",")
              .append(escape(e.sourceSystem())).append(",")
              .append(escape(e.demoData() ? "DEMO_DATA_FICTIONAL" : "LOCAL_DEMO_ENTRY"))
              .append("\n");
        }
        return sb.toString();
    }

    public static void writeAuditCsv(Path targetFile, List<AuditEvent> events) throws IOException {
        if (targetFile.getParent() != null) {
            Files.createDirectories(targetFile.getParent());
        }
        Files.writeString(targetFile, toAuditCsv(events), StandardCharsets.UTF_8);
    }

    public static String escape(String value) {
        if (value == null) {
            return "";
        }
        String neutralized = value;
        if (!neutralized.isEmpty()) {
            char first = neutralized.charAt(0);
            if (first == '=' || first == '+' || first == '-' || first == '@' || first == '\t' || first == '\r') {
                neutralized = "'" + neutralized;
            }
        }
        boolean needsQuotes = neutralized.contains(",")
                || neutralized.contains("\"")
                || neutralized.contains("\n")
                || neutralized.contains("\r");
        if (!needsQuotes) {
            return neutralized;
        }
        return "\"" + neutralized.replace("\"", "\"\"") + "\"";
    }
}
