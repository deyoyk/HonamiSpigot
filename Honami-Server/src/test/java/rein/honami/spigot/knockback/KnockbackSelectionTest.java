package rein.honami.spigot.knockback;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertSame;

import org.junit.After;
import org.junit.Test;

import rein.honami.server.combat.WorldCombatManager;

public class KnockbackSelectionTest {

	@After
	public void clearGlobalProfile() {
		WorldCombatManager.setGlobalKnockbackDefault(null);
	}

	@Test
	public void selectingAProfileUpdatesTheCombatDefault() {
		CraftKnockbackProfile profile = new CraftKnockbackProfile("minemen-test");
		KnockbackConfig.setCurrentKb(profile);

		assertSame(profile, WorldCombatManager.getGlobalKnockbackDefault());
	}

	@Test
	public void newProfilesDefaultToDisplacementDirection() {
		assertEquals("displacement", new CraftKnockbackProfile("test").getDirectionMode());
	}
}
