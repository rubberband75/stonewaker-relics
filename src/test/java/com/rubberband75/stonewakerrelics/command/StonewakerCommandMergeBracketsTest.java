package com.rubberband75.stonewakerrelics.command;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;

import org.junit.jupiter.api.Test;

/**
 * The server hands {@link org.bukkit.command.CommandExecutor#onCommand} its
 * {@code args} already whitespace-split, so a bracketed
 * {@code [stonewaker:dimensions={...}]} suffix containing spaces (like the
 * documented {@code {width: 3, height: 12}} form) arrives as several
 * fragments. {@link StonewakerCommand#mergeBracketedTokens} reassembles them
 * before positional dispatch ever sees the args array.
 */
class StonewakerCommandMergeBracketsTest {

    @Test
    void tokensWithoutBracketsPassThroughUnchanged() {
        String[] args = {"give", "relic", "@p", "tunnel", "4"};
        assertArrayEquals(args, StonewakerCommand.mergeBracketedTokens(args));
    }

    @Test
    void bracketedSuffixWithNoInternalSpacesIsAlreadyOneToken() {
        String[] args = {"give", "relic", "@p", "tunnel[stonewaker:dimensions={width:3,height:12}]", "4"};
        assertArrayEquals(args, StonewakerCommand.mergeBracketedTokens(args));
    }

    @Test
    void spacesInsideTheCompoundAreRejoinedIntoOneToken() {
        String[] raw = {
                "give", "enchanted", "@p", "ascending[stonewaker:dimensions={height:", "12,", "width:", "3}]",
                "minecraft:cobblestone", "64",
        };
        String[] expected = {
                "give", "enchanted", "@p", "ascending[stonewaker:dimensions={height: 12, width: 3}]",
                "minecraft:cobblestone", "64",
        };
        assertArrayEquals(expected, StonewakerCommand.mergeBracketedTokens(raw));
    }

    @Test
    void unclosedBracketStillMergesToEndRatherThanDroppingTokens() {
        String[] raw = {"give", "relic", "@p", "tunnel[stonewaker:dimensions={width:", "3"};
        String[] merged = StonewakerCommand.mergeBracketedTokens(raw);
        assertArrayEquals(new String[] {"give", "relic", "@p", "tunnel[stonewaker:dimensions={width: 3"}, merged);
    }
}
