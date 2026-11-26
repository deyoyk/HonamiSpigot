package rein.honami.spigot.util;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import org.junit.Test;

public class JavaModuleOpensTest {

	@Test
	public void parsesLegacyAndModernVersions() {
		assertEquals(8, JavaModuleOpens.featureVersion("1.8"));
		assertEquals(8, JavaModuleOpens.featureVersion("1.8.0_512"));
		assertEquals(11, JavaModuleOpens.featureVersion("11.0.20"));
		assertEquals(17, JavaModuleOpens.featureVersion("17"));
		assertEquals(25, JavaModuleOpens.featureVersion("25.0.3"));
	}

	@Test
	public void detectsMissingOpenFlags() {
		List<String> flags = new ArrayList<String>(Arrays.asList(JavaModuleOpens.requiredOpens()));
		assertTrue(JavaModuleOpens.hasAllOpens(flags));

		flags.remove(0);
		assertFalse(JavaModuleOpens.hasAllOpens(flags));
	}
}
