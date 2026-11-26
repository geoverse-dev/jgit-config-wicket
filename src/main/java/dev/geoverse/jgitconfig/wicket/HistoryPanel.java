package dev.geoverse.jgitconfig.wicket;
import dev.geoverse.jgitconfig.GitConfig;
import java.util.List;
public final class HistoryPanel extends OperationPanel {
 public HistoryPanel(String id,ConfigHost host){super(id,host,List.of("History","Compare revisions"),"History: A = revision (default HEAD). Compare: A = from, B = to.");}
 @Override protected ConfigHost.Access access(String action){return switch(action){case "History" -> ConfigHost.Access.READ;
case "Compare revisions" -> ConfigHost.Access.READ; default -> throw new IllegalArgumentException();};}
 @Override protected String execute(GitConfig g,String action,String a,String b) throws Exception {switch(action){case "History" -> { return g.history(ref(a),100).toString(); }
case "Compare revisions" -> { if(!host.canReadDiff()) throw new SecurityException(); return g.diff(a,b); } default -> throw new IllegalArgumentException();}}
}
