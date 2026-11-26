package dev.geoverse.jgitconfig.wicket;
import dev.geoverse.jgitconfig.GitConfig;
import java.util.List;
public final class FilesPanel extends OperationPanel {
 public FilesPanel(String id,ConfigHost host){super(id,host,List.of("List files","Read file"),"A = revision (default HEAD), B = repository-relative path.");}
 @Override protected ConfigHost.Access access(String action){return switch(action){case "List files" -> ConfigHost.Access.READ;
case "Read file" -> ConfigHost.Access.READ; default -> throw new IllegalArgumentException();};}
 @Override protected String execute(GitConfig g,String action,String a,String b) throws Exception {switch(action){case "List files" -> { return g.files(ref(a)).toString(); }
case "Read file" -> { if(!host.canReadFile(b)) throw new SecurityException(); return new String(g.readFile(ref(a),b),java.nio.charset.StandardCharsets.UTF_8); } default -> throw new IllegalArgumentException();}}
}
