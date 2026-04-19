package com.ruleweaver.loader;

import com.ruleweaver.core.model.RuleNode;

import java.util.List;

/**
 * Interface for loading rule definitions from an external source.
 */
public interface RuleSource {
    /**
     * Load and return all rules from the source.
     *
     * @return the list of parsed rule definitions
     */
    List<RuleNode> load();
}
