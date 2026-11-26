package dev.geoverse.jgitconfig.wicket;
import dev.geoverse.jgitconfig.GitConfig;
import java.util.List;
public final class StatusPanel extends OperationPanel {
 public StatusPanel(String id,ConfigHost host){super(id,host,List.of("Refresh"),"Inspect current repository status.");}
 @Override protected ConfigHost.Access access(String action){return switch(action){case "Refresh" -> ConfigHost.Access.READ; default -> throw new IllegalArgumentException();};}
 @Override protected String execute(GitConfig g,String action,String a,String b) throws Exception {switch(action){case "Refresh" -> { return g.status().toString(); } default -> throw new IllegalArgumentException();}}
}
