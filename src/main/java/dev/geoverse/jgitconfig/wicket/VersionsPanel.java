package dev.geoverse.jgitconfig.wicket;
import dev.geoverse.jgitconfig.GitConfig;
import java.util.List;
public final class VersionsPanel extends OperationPanel {
 public VersionsPanel(String id,ConfigHost host){super(id,host,List.of("List versions","Create tag"),"Create: A = tag, B = revision.");}
 @Override protected ConfigHost.Access access(String action){return switch(action){case "List versions" -> ConfigHost.Access.READ;
case "Create tag" -> ConfigHost.Access.WRITE; default -> throw new IllegalArgumentException();};}
 @Override protected String execute(GitConfig g,String action,String a,String b) throws Exception {switch(action){case "List versions" -> { return g.versions().toString(); }
case "Create tag" -> { g.createVersion(a,ref(b)); return "Version created"; } default -> throw new IllegalArgumentException();}}
}
