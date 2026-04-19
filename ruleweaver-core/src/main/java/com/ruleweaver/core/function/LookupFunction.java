package com.ruleweaver.core.function;

import java.util.List;
import com.ruleweaver.core.context.RuleContext;

/**
 * Stub for LOOKUP function. Real implementation requires external data source.
 * Currently throws UnsupportedOperationException with guidance message.
 */
public class LookupFunction implements RuleFunction {

    @Override
    public Object apply(List<Object> args, RuleContext context) {
        throw new UnsupportedOperationException(
            "LOOKUP function requires external data source configuration"
        );
    }
}
