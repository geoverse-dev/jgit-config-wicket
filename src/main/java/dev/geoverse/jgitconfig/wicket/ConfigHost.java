package dev.geoverse.jgitconfig.wicket;
import java.io.Serializable;
import dev.geoverse.jgitconfig.GitConfig;
/** Host-owned authorization and repository access. Never capture an open GitConfig in a page. */
public interface ConfigHost extends Serializable {
 enum Access { READ, WRITE, REMOTE, FETCH, PUBLISH, UPDATE }
 void authorize(Access access) throws Exception;
 GitConfig open() throws Exception;
 GitConfig.Identity identity() throws Exception;
 default GitConfig.Credentials credentials(String remote) throws Exception { return null; }
 default String configuredRemote() throws Exception { return null; }
 default void prepareRemote(GitConfig config,String remote) throws Exception {}
 default GitConfig.RemoteState remoteState(GitConfig config,String remote) throws Exception { authorize(Access.READ);return config.remoteState(remote); }
 default void addRemote(GitConfig config,String remote,String url) throws Exception { authorize(Access.REMOTE);config.addRemote(remote,url); }
 default void fetch(GitConfig config,String remote) throws Exception { authorize(Access.FETCH);prepareRemote(config,remote);try(var c=credentials(remote)){config.fetch(remote,c);} }
 default void publish(GitConfig config,String remote) throws Exception { authorize(Access.PUBLISH);prepareRemote(config,remote);try(var c=credentials(remote)){config.push(remote,c);} }
 default void updateFromRemote(GitConfig config,String remote,String branch) throws Exception { authorize(Access.UPDATE);prepareRemote(config,remote);try(var c=credentials(remote)){config.pull(remote,branch,c);} }
 default void restore(GitConfig config,String revision,String message) throws Exception { authorize(Access.WRITE);config.restore(revision,message,identity()); }
 default void checkout(GitConfig config,String revision) throws Exception { authorize(Access.WRITE);config.checkout(revision); }
 default void activateBranch(GitConfig config,String branch) throws Exception { authorize(Access.WRITE);config.activateBranch(branch); }
 default boolean activationPending() { return false; }
 default String previewRevision(GitConfig config,String revision) throws Exception {
  authorize(Access.READ);String parent=config.parentRevision(revision);
  return (parent==null?dev.geoverse.jgitconfig.ConfigurationSnapshot.empty():config.snapshot(parent)).preview(config.snapshot(revision),this::canPreviewFile);
 }
 default String failureMessage(Exception failure) {return dev.geoverse.jgitconfig.ConfigurationFailure.message(dev.geoverse.jgitconfig.ConfigurationFailure.classify(failure));}
 default boolean canReadFile(String path) { return false; }
 default boolean canPreviewFile(String path) { return canReadFile(path); }
 default boolean canReadDiff() { return false; }
 default java.util.List<String> customIgnoreRules() throws Exception { return java.util.List.of(); }
 default java.util.List<String> managedIgnoreRules() throws Exception { return java.util.List.of(); }
 default String describePath(String path) { return path; }
 default void discardChanges(GitConfig config) throws Exception { config.discardChanges(); }
}
