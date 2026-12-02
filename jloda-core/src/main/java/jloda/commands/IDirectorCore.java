/*
 * IDirectorCore.java Copyright (C) 2026 Daniel H. Huson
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

import jloda.util.CanceledException;

/**
 * the toolkit-neutral part of a director: executing commands, and the state of the project.
 * Everything that names a window, a viewer or a command manager is added by the toolkit-specific
 * interface that extends this one, such as jloda.swing.director.IDirector.
 * Daniel Huson, 12.2026
 */
public interface IDirectorCore {
	// update targets
	String ALL = "ALL";
	String TITLE = "TITLE";
	String ENABLE_STATE = "enable_state";

	/**
	 * execute a command
	 */
	void execute(String command);

	/**
	 * execute a command
	 */
	boolean executeImmediately(String command);

	/**
	 * update viewers
	 *
	 * @param what update target
	 */
	void notifyUpdateViewer(String what);

	/**
	 * get the project title
	 *
	 * @return title
	 */
	String getTitle();

	/**
	 * set the dirty flag
	 */
	void setDirty(boolean dirty);

	/**
	 * get the dirty flag
	 *
	 * @return dirty
	 */
	boolean getDirty();

	/**
	 * set the project id
	 */
	void setID(int id);

	/**
	 * get the project id
	 *
	 * @return id
	 */
	int getID();

	/**
	 * close this director
	 */
	void close() throws CanceledException;

	/**
	 * tell  directed viewers to lock input
	 */
	void notifyLockInput();

	/**
	 * tell directed viewers to unlock input
	 */
	void notifyUnlockInput();

	boolean isInternalDocument();

	void setInternalDocument(boolean isInternalDocument);
}
