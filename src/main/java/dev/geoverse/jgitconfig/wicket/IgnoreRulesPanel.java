package dev.geoverse.jgitconfig.wicket;
import dev.geoverse.jgitconfig.GitConfig;
import java.util.List;
public final class IgnoreRulesPanel extends OperationPanel {
 public IgnoreRulesPanel(String id,ConfigHost host){super(id,host,List.of("Show managed rules","Show custom rules","Replace custom rules"),"Replace: A = custom rules, one per line. Managed rules are read-only.");}
 @Override protected ConfigHost.Access access(String action){return switch(action){case "Show managed rules" -> ConfigHost.Access.READ;
case "Show custom rules" -> ConfigHost.Access.READ;
case "Replace custom rules" -> ConfigHost.Access.WRITE; default -> throw new IllegalArgumentException();};}
 @Override protected String execute(GitConfig g,String action,String a,String b) throws Exception {switch(action){case "Show managed rules" -> { return String.join("\n",host.managedIgnoreRules()); }
case "Show custom rules" -> { return String.join("\n",host.customIgnoreRules()); }
case "Replace custom rules" -> { g.updateIgnoreRules(a.lines().toList()); return "Custom rules updated"; } default -> throw new IllegalArgumentException();}}
}
