package de.regelsuche.docs;

import java.util.List;

record ScenarioRulePack(String id, List<ScenarioRule> rules) {
    ScenarioRulePack {
        rules = rules == null ? List.of() : List.copyOf(rules);
    }
}
