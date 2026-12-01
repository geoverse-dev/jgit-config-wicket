package dev.geoverse.jgitconfig.wicket;
import java.io.Serializable;
import dev.geoverse.jgitconfig.GitConfig;
/** Host-owned authorization and repository access. Never capture an open GitConfig in a page. */
public interface ConfigHost extends Serializable {
 enum Access { READ, WRITE, REMOTE }
 void authorize(Access access) throws Exception;
 GitConfig open() throws Exception;
 GitConfig.Identity identity() throws Exception;
 default GitConfig.Credentials credentials(String remote) throws Exception { return null; }
 default boolean canReadFile(String path) { return false; }
 default boolean canReadDiff() { return false; }
 default java.util.List<String> customIgnoreRules() throws Exception { return java.util.List.of(); }
 default java.util.List<String> managedIgnoreRules() throws Exception { return java.util.List.of(); }
 default String describePath(String path) { return path; }
 default void discardChanges(GitConfig config) throws Exception { config.discardChanges(); }
}
