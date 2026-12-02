/*
 * CommandInterpreter.java Copyright (C) 2026 Daniel H. Huson
 *
 *  (Some files contain contributions from other authors, who are then mentioned separately.)
 *
 *  This program is free software: you can redistribute it and/or modify
 *  it under the terms of the GNU General Public License as published by
 *  the Free Software Foundation, either version 3 of the License, or
 *  (at your option) any later version.
 *
 *  This program is distributed in the hope that it will be useful,
 *  but WITHOUT ANY WARRANTY; without even the implied warranty of
 *  MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 *  GNU General Public License for more details.
 *
 *  You should have received a copy of the GNU General Public License
 *  along with this program.  If not, see <http://www.gnu.org/licenses/>.
 *
 */

package jloda.commands;

import jloda.util.Basic;
import jloda.util.CanceledException;
import jloda.util.StringUtils;
import jloda.util.parse.NexusStreamParser;

import java.io.IOException;
import java.io.StringReader;
import java.util.*;
import java.util.function.Consumer;

/**
 * looks up commands by the first tokens of their syntax and executes them, without any user interface.
 * <p>
 * The static methods hold the logic that jloda.swing.commands.CommandManager used to contain, and that class
 * now calls them, so that there is one copy of it. An instance is a small registry for a program that has
 * commands but no command manager.
 * Daniel Huson, 12.2026
 */
public class CommandInterpreter {
	private final List<ICommandCore> commands = new ArrayList<>();
	private final Map<String, ICommandCore> name2Command = new HashMap<>();
	private final Map<String, ICommandCore> startsWith2Command = new HashMap<>();

	private String undoCommand;
	private boolean returnOnCommandNotFound = false;

	/**
	 * register a command. If two commands start with the same tokens and one class extends the other, then
	 * the more general one is kept, as in jloda.swing.commands.CommandManager
	 */
	public void add(ICommandCore command) {
		var name = command.getAltName();
		if (name == null)
			name = command.getName();
		name2Command.put(name, command);
		register(startsWith2Command, command);
		commands.add(command);
	}

	public void addAll(Collection<? extends ICommandCore> commands) {
		for (var command : commands)
			add(command);
	}

	/**
	 * enters a command into a starts-with map, applying the rule for two commands that start with the same tokens
	 */
	public static <C extends ICommandCore> void register(Map<String, C> startsWith2Command, C command) {
		final var startsWith = command.getStartsWith();
		if (startsWith != null) {
			final var prev = startsWith2Command.get(startsWith);
			if (prev != null) {
				if (prev.getClass().isAssignableFrom(command.getClass())) // command extends prev
				{
				} else if (command.getClass().isAssignableFrom(prev.getClass())) // prev extends command
				{
					startsWith2Command.put(startsWith, command);
				}
			} else
				startsWith2Command.put(startsWith, command);
		}
	}

	/**
	 * execute
	 */
	public void execute(String commandString) throws IOException {
		commandString = StringUtils.protectBackSlashes(commandString);  // need this for windows paths
		execute(new NexusStreamParser(new StringReader(commandString)));
	}

	/**
	 * execute a stream of commands
	 */
	public void execute(NexusStreamParser np) throws IOException {
		execute(np, startsWith2Command.values(), commands, returnOnCommandNotFound, undo -> undoCommand = undo);
	}

	/**
	 * execute a stream of commands
	 *
	 * @param candidates              the commands that can be matched, one per starts-with string
	 * @param allCommands             all commands, used to suggest similar ones when none matches
	 * @param returnOnCommandNotFound stop at the first command that cannot be matched, rather than skip a token
	 * @param undoCommandSetter       is given the undo command of each command before it is applied (null for Undo itself)
	 */
	public static void execute(NexusStreamParser np, Collection<? extends ICommandCore> candidates, Collection<? extends ICommandCore> allCommands,
							   boolean returnOnCommandNotFound, Consumer<String> undoCommandSetter) throws IOException {
		while (np.peekNextToken() != NexusStreamParser.TT_EOF) {
			if (np.peekMatchIgnoreCase(";")) {
				np.matchIgnoreCase(";"); // skip empty command
			} else {
				var found = false;
				for (var command : candidates) {
					if (command.getStartsWith() != null && np.peekMatchIgnoreCase(command.getStartsWith())) {
						try {
							if (command.getName() != null && command.getName().equals("Undo"))
								undoCommandSetter.accept(null);
							else
								undoCommandSetter.accept(command.getUndo());
							command.apply(np);
						} catch (CanceledException e) {
							throw e;
						} catch (Exception e) {
							Basic.caught(e);
							System.err.println("Command usage: " + command.getSyntax() + " - " + command.getDescription());
							throw new IOException(e.getMessage());
						}
						found = true;
						break;
					}
				}
				if (!found) {
					if (returnOnCommandNotFound) {
						final var command = np.getWordRespectCase();
						System.err.println("Failed to parse command: " + command + " " + StringUtils.toString(np.getTokensRespectCase(null, ";"), " "));
						final var similar = getUsageStartsWith(allCommands, command);
						if (similar.length() > 0) {
							System.err.println("Similar commands:");
							System.err.print(similar);
						}
						return;
					} else
						System.err.println("Failed to parse command: '" + np.getWordRespectCase() + "'");
				}
			}
		}
	}

	/**
	 * gets the usage of all commands
	 *
	 * @return usage
	 */
	public String getUsage() {
		return getUsage(commands, null);
	}

	/**
	 * gets the usage of all commands
	 *
	 * @param keywords set of keywords, if not null or empty, at least one of these words must appear in the syntax or description
	 * @return usage
	 */
	public static String getUsage(Collection<? extends ICommandCore> commands, Set<String> keywords) {
		final var lines = new TreeSet<String>();
		for (var command : commands) {
			if (command.getSyntax() != null) {
				var ok = keywords == null || keywords.size() == 0;
				if (!ok) {
					for (var keyword : keywords) {
						if (command.getSyntax().toLowerCase().contains(keyword.toLowerCase())) {
							ok = true;
							break;
						}
						if (command.getDescription() != null && command.getDescription().toLowerCase().contains(keyword.toLowerCase())) {
							ok = true;
							break;
						}
					}
				}
				if (ok)
					lines.add(command.getSyntax() + " - " + command.getDescription() + "\n");
			}
		}
		final var buf = new StringBuilder();
		for (var line : lines) {
			buf.append(line);
		}
		return buf.toString();
	}

	/**
	 * gets the usage of all commands whose syntax starts with the given string
	 *
	 * @return usage
	 */
	public static String getUsageStartsWith(Collection<? extends ICommandCore> commands, String name) {
		final var lines = new TreeSet<String>();
		for (var command : commands) {
			final var syntaxString = command.getSyntax();
			if (syntaxString != null && syntaxString.trim().toLowerCase().startsWith(name))
				lines.add(syntaxString + " - " + command.getDescription() + "\n");
		}
		final var buf = new StringBuilder();
		for (var line : lines) {
			buf.append(line);
		}
		return buf.toString();
	}

	/**
	 * get the named command
	 *
	 * @return command
	 */
	public ICommandCore getCommand(String name) {
		return name2Command.get(name);
	}

	public List<ICommandCore> getAllCommands() {
		return commands;
	}

	public String getUndoCommand() {
		return undoCommand;
	}

	public boolean isReturnOnCommandNotFound() {
		return returnOnCommandNotFound;
	}

	public void setReturnOnCommandNotFound(boolean returnOnCommandNotFound) {
		this.returnOnCommandNotFound = returnOnCommandNotFound;
	}
}
