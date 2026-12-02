/*
 * IDirector.java Copyright (C) 2026 Daniel H. Huson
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

package jloda.swing.director;

import jloda.commands.IDirectorCore;
import jloda.swing.commands.CommandManager;

import java.awt.*;

/**
 * director interface. The toolkit-neutral part (executing a command, the state of the project) is inherited
 * from IDirectorCore, this adds what refers to Swing viewers and command managers
 * Daniel Huson, 3.2007
 */
public interface IDirector extends IDirectorCore {
	/**
	 * execute a command using the provided command manager
	 */
	void execute(String command, CommandManager commandManager);

	/**
	 * execute a command using the provided command manager
	 */
	void execute(String command, CommandManager commandManager, Component parent);

	/**
	 * execute a command using the provided command manager
	 */
	boolean executeImmediately(String command, CommandManager commandManager);

	/**
	 * adds a viewer
	 */
	IDirectableViewer addViewer(IDirectableViewer viewer);

	/**
	 * remove a given viewer
	 */
	void removeViewer(IDirectableViewer viewer);

	/**
	 * gets the main viewer associated with this director
	 *
	 * @return main viewer
	 */
	IMainViewer getMainViewer();

	/**
	 * returns a viewer of the given class
	 *
	 * @return viewer of the given class, or null
	 */
	IDirectableViewer getViewerByClass(Class aClass);
}
