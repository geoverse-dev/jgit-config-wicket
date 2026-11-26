package dev.geoverse.jgitconfig.wicket;
import org.junit.Test;
import static org.junit.Assert.*;
import dev.geoverse.jgitconfig.GitConfig;
public class ConfigHostTest {
 @Test public void sensitiveReadsDefaultToDenied() throws Exception {
  ConfigHost h=new ConfigHost(){public void authorize(Access a){throw new SecurityException();} public GitConfig open(){throw new UnsupportedOperationException();} public GitConfig.Identity identity(){throw new UnsupportedOperationException();}};
  assertFalse(h.canReadFile("secret.xml")); assertFalse(h.canReadDiff()); assertNull(h.credentials("origin"));
 }
}
