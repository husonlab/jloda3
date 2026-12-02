/*
 * ICommandCore.java Copyright (C) 2026 Daniel H. Huson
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

import jloda.util.parse.NexusStreamParser;

/**
 * the toolkit-neutral part of a command: what it is called, how it is written in the command language, and
 * how it is executed. Nothing here refers to Swing or JavaFX, so that a command can be looked up and run
 * from a script by a program that has no user interface.
 * <p>
 * How a command is presented (icon, accelerator key, the action behind a menu item) is added by the
 * toolkit-specific interfaces that extend this one, such as jloda.swing.commands.ICommand.
 * Daniel Huson, 12.2026
 */
public interface ICommandCore {
	/**
	 * get the name to be used as a menu label
	 *
	 * @return name
	 */
	String getName();

	/**
	 * get an alternative name used to identify this command
	 *
	 * @return name
	 */
	String getAltName();

	/**
	 * initial tokens used to identify the command
	 *
	 * @return first tokens
	 */
	String getStartsWith();

	/**
	 * get description to be used as a tooltip
	 *
	 * @return description
	 */
	String getDescription();

	/**
	 * get command-line syntax. First two tokens are used to identify the command
	 *
	 * @return usage
	 */
	String getSyntax();

	/**
	 * is this a critical command that can only be executed when no other command is running?
	 *
	 * @return true, if critical
	 */
	boolean isCritical();

	/**
	 * is the command currently applicable? Used to set enable state of command
	 *
	 * @return true, if command can be applied
	 */
	boolean isApplicable();

	/**
	 * parses the given command and executes it
	 */
	void apply(NexusStreamParser np) throws Exception;

	/**
	 * gets the command needed to undo this command
	 *
	 * @return undo command
	 */
	String getUndo();
}
