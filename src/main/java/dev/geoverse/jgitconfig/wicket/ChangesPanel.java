package dev.geoverse.jgitconfig.wicket;
import dev.geoverse.jgitconfig.GitConfig;
import java.util.List;
public final class ChangesPanel extends OperationPanel {
 public ChangesPanel(String id,ConfigHost host){super(id,host,List.of("Status","Working diff","Staged diff","Commit all changes"),"Commit: A = message. Commits all eligible changes.");}
 @Override protected ConfigHost.Access access(String action){return switch(action){case "Status" -> ConfigHost.Access.READ;
case "Working diff" -> ConfigHost.Access.READ;
case "Staged diff" -> ConfigHost.Access.READ;
case "Commit all changes" -> ConfigHost.Access.WRITE; default -> throw new IllegalArgumentException();};}
 @Override protected String execute(GitConfig g,String action,String a,String b) throws Exception {switch(action){case "Status" -> { return g.status().changes().toString(); }
case "Working diff" -> { if(!host.canReadDiff()) throw new SecurityException(); return g.workingDiff(false); }
case "Staged diff" -> { if(!host.canReadDiff()) throw new SecurityException(); return g.workingDiff(true); }
case "Commit all changes" -> { return g.commit(a,host.identity()).id(); } default -> throw new IllegalArgumentException();}}
}
