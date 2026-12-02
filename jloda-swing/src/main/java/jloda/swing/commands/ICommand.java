/*
 * ICommand.java Copyright (C) 2026 Daniel H. Huson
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

package jloda.swing.commands;

import jloda.commands.ICommandCore;
import jloda.swing.director.IDirectableViewer;
import jloda.swing.director.IDirector;

import javax.swing.*;
import java.awt.event.ActionEvent;

/**
 * basic command interface. The toolkit-neutral part (name, syntax, apply) is inherited from ICommandCore,
 * this adds what is needed to present a command in a Swing user interface
 * Daniel Huson, 5.2010
 */
public interface ICommand extends ICommandCore {
	/**
	 * set the director
	 */
	void setDir(IDirector dir);

	/**
	 * get the director
	 */
	IDirector getDir();

	/**
	 * set the command manager. This is required for all commands that call the "execute" method
	 */
	void setCommandManager(CommandManager commandManager);

	/**
	 * get the associated command manager
	 *
	 * @return commandManager
	 */
	CommandManager getCommandManager();

	/**
	 * get icon to be used in menu or button
	 *
	 * @return icon
	 */
	ImageIcon getIcon();

	/**
	 * gets the accelerator key  to be used in menu
	 *
	 * @return accelerator key
	 */
	KeyStroke getAcceleratorKey();

	/**
	 * action to be performed
	 */
	void actionPerformed(ActionEvent ev);

	/**
	 * sets the  viewer
	 */
	void setViewer(IDirectableViewer viewer);

	/**
	 * gets the  viewer
	 *
	 * @return viewer
	 */
	IDirectableViewer getViewer();

	/**
	 * sets the viewer in the case that the viewer is not an  IDirectableViewer
	 */
	void setParent(Object viewer);

	/**
	 * gets the  viewer in the case that the viewer is not an  IDirectableViewer
	 *
	 * @return viewer
	 */
	Object getParent();

	/**
	 * get the autorepeat interval. 0 means no autorepeat
	 */
	int getAutoRepeatInterval();

	/**
	 * set  the autorepeat interval. 0 means no autorepeat
	 */
	void setAutoRepeatInterval(int autoRepeatInterval);

	/**
	 * Action to be performed in case of autorepeat
	 */
	void actionPerformedAutoRepeat(ActionEvent ev);
}
