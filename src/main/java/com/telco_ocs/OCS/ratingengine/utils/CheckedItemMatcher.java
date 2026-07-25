package com.telco_ocs.OCS.ratingengine.utils;

import com.telco_ocs.OCS.ratingengine.model.AAARecord;
import com.telco_ocs.OCS.ratingengine.model.ErrorRatedRecord;
import com.telco_ocs.OCS.ratingengine.model.RatedRecord;

import java.lang.reflect.Field;
import java.math.BigDecimal;

public class CheckedItemMatcher {

    private static final String[] OPERATORS = {"<=", ">=", "!=", "=", "<", ">"};

    public static boolean matches(String checkedItemExpr, AbstractRate record) {
        if (checkedItemExpr == null || checkedItemExpr.trim().isEmpty()) return true;
        return evaluateLogicalExpression(checkedItemExpr, record);
    }


    private static boolean evaluateLogicalExpression(String expr, AbstractRate record) {
        // Split by OR first
        String[] orParts = expr.split("\\|\\|");

        for (String orPart : orParts) {
            // Split by AND
            String[] andParts = orPart.split("&&");

            boolean allAndMatch = true;

            for (String andExpr : andParts) {
                boolean match = evaluateSingleExpression(andExpr.trim(), record);
                if (!match) {
                    allAndMatch = false;
                    break;
                }
            }

            if (allAndMatch) {
                return true; // one OR clause satisfied
            }
        }

        return false;
    }

    private static boolean evaluateSingleExpression(String expr, AbstractRate record) {
        for (String op : OPERATORS) {
            int idx = expr.indexOf(op);
            if (idx > 0) {
                String field = expr.substring(0, idx).trim();
                String valueStr = expr.substring(idx + op.length()).trim();

                try {
                    Field recordField = record instanceof AAARecord?AAARecord.class.getDeclaredField(field):record instanceof ErrorRatedRecord ?ErrorRatedRecord.class.getDeclaredField(field): RatedRecord.class.getDeclaredField(field);
                    recordField.setAccessible(true);
                    Object recordValue = recordField.get(record);

                    if (recordValue == null) return false;

                    return compare(recordValue, valueStr, op);
                } catch (NoSuchFieldException | IllegalAccessException e) {
                    e.printStackTrace();
                    return false;
                }
            }
        }

        return false;
    }

    private static boolean compare(Object recordValue, String valueStr, String operator) {
        if (recordValue instanceof String) {
            switch (operator) {
                case "=": return recordValue.equals(valueStr);
                case "!=": return !recordValue.equals(valueStr);
                default: return false;
            }
        }

        try {
            BigDecimal recordNum = new BigDecimal(recordValue.toString());
            BigDecimal valueNum = new BigDecimal(valueStr);

            switch (operator) {
                case "=": return recordNum.compareTo(valueNum) == 0;
                case "!=": return recordNum.compareTo(valueNum) != 0;
                case "<": return recordNum.compareTo(valueNum) < 0;
                case ">": return recordNum.compareTo(valueNum) > 0;
                case "<=": return recordNum.compareTo(valueNum) <= 0;
                case ">=": return recordNum.compareTo(valueNum) >= 0;
            }
        } catch (NumberFormatException e) {
            return false;
        }

        return false;
    }
}
