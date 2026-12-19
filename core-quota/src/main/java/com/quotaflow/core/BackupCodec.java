package com.quotaflow.core;

import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import com.google.gson.JsonParser;
import com.quotaflow.core.BackupData.BackupExpense;
import java.math.BigDecimal;
import java.time.DateTimeException;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** Reads and writes backups as JSON; {@link #fromJson} validates everything before returning. */
public final class BackupCodec {
    public static final int FORMAT_VERSION = 1;

    private BackupCodec() {
    }

    public static String toJson(BackupData data) {
        JsonObject root = new JsonObject();
        root.addProperty("version", FORMAT_VERSION);
        root.addProperty("defaultIncomeInr", data.defaultIncomeInr());

        JsonObject months = new JsonObject();
        data.monthIncomes().forEach(months::addProperty);
        root.add("monthIncomes", months);

        JsonArray items = new JsonArray();
        for (BudgetItem item : data.items()) {
            JsonObject o = new JsonObject();
            o.addProperty("id", item.id());
            o.addProperty("name", item.name());
            o.addProperty("monthlyQuotaInr", item.monthlyQuotaInr());
            o.addProperty("mode", item.mode().name());
            items.add(o);
        }
        root.add("items", items);

        JsonArray expenses = new JsonArray();
        for (BackupExpense e : data.expenses()) {
            JsonObject o = new JsonObject();
            o.addProperty("itemId", e.itemId());
            o.addProperty("date", e.date().toString());
            o.addProperty("amountInr", e.amountInr());
            if (e.note() != null) {
                o.addProperty("note", e.note());
            }
            expenses.add(o);
        }
        root.add("expenses", expenses);

        JsonArray commitments = new JsonArray();
        for (Commitment c : data.commitments()) {
            JsonObject o = new JsonObject();
            o.addProperty("id", c.id());
            o.addProperty("name", c.name());
            o.addProperty("plannedInr", c.plannedInr());
            commitments.add(o);
        }
        root.add("commitments", commitments);

        JsonArray payments = new JsonArray();
        for (CommitmentPayment p : data.commitmentPayments()) {
            JsonObject o = new JsonObject();
            o.addProperty("commitmentId", p.commitmentId());
            o.addProperty("month", p.month().toString());
            o.addProperty("amountInr", p.amountInr());
            payments.add(o);
        }
        root.add("commitmentPayments", payments);

        JsonArray holdings = new JsonArray();
        for (Holding h : data.holdings()) {
            JsonObject o = new JsonObject();
            o.addProperty("id", h.id());
            o.addProperty("name", h.name());
            o.addProperty("assetClass", h.assetClass().name());
            o.addProperty("investedInr", h.investedInr());
            o.addProperty("currentInr", h.currentInr());
            holdings.add(o);
        }
        root.add("holdings", holdings);
        return new GsonBuilder().setPrettyPrinting().create().toJson(root);
    }

    public static BackupData fromJson(String json) {
        try {
            JsonElement parsed = JsonParser.parseString(json);
            if (!parsed.isJsonObject()) {
                throw new BackupFormatException("Backup root must be a JSON object");
            }
            JsonObject root = parsed.getAsJsonObject();
            int version = root.has("version") ? root.get("version").getAsInt() : -1;
            if (version != FORMAT_VERSION) {
                throw new BackupFormatException("Unsupported backup version: " + version);
            }
            BigDecimal defaultIncome = amount(root, "defaultIncomeInr");

            Map<String, BigDecimal> monthIncomes = new LinkedHashMap<>();
            for (Map.Entry<String, JsonElement> e : obj(root, "monthIncomes").entrySet()) {
                YearMonth.parse(e.getKey());
                monthIncomes.put(e.getKey(), nonNegative(e.getValue().getAsBigDecimal(), "monthIncomes"));
            }

            List<BudgetItem> items = new ArrayList<>();
            Set<String> ids = new HashSet<>();
            for (JsonElement el : array(root, "items")) {
                JsonObject o = el.getAsJsonObject();
                String id = string(o, "id");
                if (id.isEmpty() || !ids.add(id)) {
                    throw new BackupFormatException("Missing or duplicate item id: '" + id + "'");
                }
                items.add(new BudgetItem(id, string(o, "name"), amount(o, "monthlyQuotaInr"),
                        BudgetMode.valueOf(string(o, "mode"))));
            }

            List<BackupExpense> expenses = new ArrayList<>();
            for (JsonElement el : array(root, "expenses")) {
                JsonObject o = el.getAsJsonObject();
                String itemId = string(o, "itemId");
                if (!ids.contains(itemId)) {
                    throw new BackupFormatException("Expense references unknown item: " + itemId);
                }
                String note = o.has("note") && !o.get("note").isJsonNull() ? o.get("note").getAsString() : null;
                expenses.add(new BackupExpense(itemId, LocalDate.parse(string(o, "date")),
                        amount(o, "amountInr"), note));
            }

            // Optional: backups written before commitments existed omit these arrays.
            List<Commitment> commitments = new ArrayList<>();
            Set<String> commitmentIds = new HashSet<>();
            if (root.has("commitments")) {
                for (JsonElement el : array(root, "commitments")) {
                    JsonObject o = el.getAsJsonObject();
                    String id = string(o, "id");
                    if (id.isEmpty() || !commitmentIds.add(id)) {
                        throw new BackupFormatException("Missing or duplicate commitment id: '" + id + "'");
                    }
                    commitments.add(new Commitment(id, string(o, "name"), amount(o, "plannedInr")));
                }
            }
            List<CommitmentPayment> payments = new ArrayList<>();
            if (root.has("commitmentPayments")) {
                Set<String> seen = new HashSet<>();
                for (JsonElement el : array(root, "commitmentPayments")) {
                    JsonObject o = el.getAsJsonObject();
                    String commitmentId = string(o, "commitmentId");
                    if (!commitmentIds.contains(commitmentId)) {
                        throw new BackupFormatException("Payment references unknown commitment: " + commitmentId);
                    }
                    YearMonth month = YearMonth.parse(string(o, "month"));
                    if (!seen.add(commitmentId + "|" + month)) {
                        throw new BackupFormatException("Duplicate payment for " + commitmentId + " in " + month);
                    }
                    payments.add(new CommitmentPayment(commitmentId, month, amount(o, "amountInr")));
                }
            }

            List<Holding> holdings = new ArrayList<>();
            if (root.has("holdings")) {
                Set<String> holdingIds = new HashSet<>();
                for (JsonElement el : array(root, "holdings")) {
                    JsonObject o = el.getAsJsonObject();
                    String id = string(o, "id");
                    if (id.isEmpty() || !holdingIds.add(id)) {
                        throw new BackupFormatException("Missing or duplicate holding id: '" + id + "'");
                    }
                    holdings.add(new Holding(id, string(o, "name"), AssetClass.valueOf(string(o, "assetClass")),
                            amount(o, "investedInr"), amount(o, "currentInr")));
                }
            }
            return new BackupData(defaultIncome, monthIncomes, items, expenses, commitments, payments, holdings);
        } catch (BackupFormatException e) {
            throw e;
        } catch (JsonParseException | IllegalStateException | ClassCastException
                 | UnsupportedOperationException | DateTimeException | IllegalArgumentException e) {
            throw new BackupFormatException("Invalid backup file: " + e.getMessage(), e);
        }
    }

    private static String string(JsonObject o, String key) {
        if (!o.has(key) || o.get(key).isJsonNull()) {
            throw new BackupFormatException("Missing field: " + key);
        }
        return o.get(key).getAsString();
    }

    private static BigDecimal amount(JsonObject o, String key) {
        if (!o.has(key) || o.get(key).isJsonNull()) {
            throw new BackupFormatException("Missing field: " + key);
        }
        return nonNegative(o.get(key).getAsBigDecimal(), key);
    }

    private static BigDecimal nonNegative(BigDecimal v, String key) {
        if (v.signum() < 0) {
            throw new BackupFormatException("Negative amount in " + key);
        }
        return v;
    }

    private static JsonObject obj(JsonObject o, String key) {
        if (!o.has(key) || !o.get(key).isJsonObject()) {
            throw new BackupFormatException("Missing object: " + key);
        }
        return o.getAsJsonObject(key);
    }

    private static JsonArray array(JsonObject o, String key) {
        if (!o.has(key) || !o.get(key).isJsonArray()) {
            throw new BackupFormatException("Missing array: " + key);
        }
        return o.getAsJsonArray(key);
    }
}
