/*
 * ModifyClassificationsDAA.java Copyright (C) 2026 Daniel H. Huson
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

package jloda.megan.daa.io;

import jloda.util.ListOfLongs;

import java.io.IOException;
import java.util.Map;
import java.util.TreeMap;

/**
 * modifies a DAA file
 * Daniel Huson, 8.2015
 */
public class ModifyClassificationsDAA {
	/**
	 * A key block is: name, number of classes, and per class: id (int), weight (int), number of reads (int), offset
	 * of its read locations (long). Since 11.2026 this may be followed by: this number, a count, and for each
	 * class whose weight does not fit an int: id (int), weight (long). A file in which every weight fits has no
	 * such list and is byte for byte what it was before.
	 */
	public static final int LARGE_WEIGHTS_MAGIC_NUMBER = 0x4D573634; // "MW64"


	/**
	 * update the classifications. The aux data is kept. If this fails, then the file is left without any classifications, but with
	 * its aux data, so that it can be reanalyzed
	 */
	public static void saveClassifications(DAAHeader header, String[] cNames, Map<Integer, ListOfLongs>[] fName2ClassId2Location, Map<Integer, Double>[] fName2ClassId2Weight) throws IOException {
		final byte[] auxData = DAAParser.getBlock(header, BlockType.megan_aux_data);

		// until all is written, the file does not count as meganized. Should the program be killed, then the parameters
		// are lost, and the file must not be reanalyzed using the default ones
		final int meganVersion = header.getReserved3();
		header.setReserved3(0);
		try {
			DAAModifier.removeMEGANClassificationData(header);
		} catch (IOException ex) {
			header.setReserved3(meganVersion);
			throw ex;
		}

		try {
			writeClassifications(header, cNames, fName2ClassId2Location, fName2ClassId2Weight);
			finish(header, auxData, meganVersion);
		} catch (Throwable ex) {
			try {
				header.setReserved3(0);
				DAAModifier.removeMEGANClassificationData(header);
				finish(header, auxData, meganVersion);
			} catch (IOException | RuntimeException ex2) {
				ex.addSuppressed(ex2);
			}
			throw ex;
		}
	}

	/**
	 * puts back the aux data and the MEGAN version, behind whatever classifications the header lists
	 */
	private static void finish(DAAHeader header, byte[] auxData, int meganVersion) throws IOException {
		header.setReserved3(meganVersion);
		if (auxData != null)
			DAAModifier.appendBlocks(header, BlockType.megan_aux_data, new byte[][]{auxData}, new int[]{auxData.length});
		else {
			header.save();
			DAAModifier.removeBytesAfterLastBlock(header);
		}
	}

	private static void writeClassifications(DAAHeader header, String[] cNames, Map<Integer, ListOfLongs>[] fName2ClassId2Location, Map<Integer, Double>[] fName2ClassId2Weight) throws IOException {
		for (int c = 0; c < cNames.length; c++) {
			final String cName = cNames[c];

			final ByteOutputStream outputStreamClassKeys = new ByteOutputStream(1000000);
			final OutputWriterLittleEndian writerClassKeys = new OutputWriterLittleEndian(outputStreamClassKeys);

			final ByteOutputStream outputStreamClassReadLocationsDump = new ByteOutputStream(1000000);
			final OutputWriterLittleEndian writerClassReadLocationsDump = new OutputWriterLittleEndian(outputStreamClassReadLocationsDump);

			final Map<Integer, ListOfLongs> id2locations = fName2ClassId2Location[c];

			writerClassKeys.writeNullTerminatedString(cName.getBytes());
			writerClassKeys.writeInt(id2locations.size());

			writerClassReadLocationsDump.writeNullTerminatedString(cName.getBytes());

			final Map<Integer, Long> largeWeights = new TreeMap<>();

			for (int classId : id2locations.keySet()) {
				writerClassKeys.writeInt(classId);
				final double weight = fName2ClassId2Weight[c].get(classId);
				// an entry holds the weight as a 32-bit int. A weight above that - "Not assigned" on a long-read run
				// with more than 2.1 Gb of aligned bases - is written here as the largest int, which is what a
				// reader from before 11.2026 gets, and in full in the list that follows the entries
				if (weight > Integer.MAX_VALUE) {
					writerClassKeys.writeInt(Integer.MAX_VALUE);
					largeWeights.put(classId, Math.round(weight));
				} else
					writerClassKeys.writeInt((int) weight);
				final ListOfLongs list = id2locations.get(classId);
				writerClassKeys.writeInt(list.size());
				writerClassKeys.writeLong(writerClassReadLocationsDump.getPosition()); // offset
				for (int i = 0; i < list.size(); i++) {
					writerClassReadLocationsDump.writeLong(list.get(i));
				}
			}

			if (!largeWeights.isEmpty()) {
				writerClassKeys.writeInt(LARGE_WEIGHTS_MAGIC_NUMBER);
				writerClassKeys.writeInt(largeWeights.size());
				for (var entry : largeWeights.entrySet()) {
					writerClassKeys.writeInt(entry.getKey());
					writerClassKeys.writeLong(entry.getValue());
				}
			}

			// what is left of the previous classes is not cut off yet: on a full disk, its space is needed for those still to come
			DAAModifier.writeBlocks(header,
					new BlockType[]{BlockType.megan_classification_key_block, BlockType.megan_classification_dump_block},
					new byte[][]{outputStreamClassKeys.getBytes(), outputStreamClassReadLocationsDump.getBytes()},
					new int[]{outputStreamClassKeys.size(), outputStreamClassReadLocationsDump.size()});
		}
	}
}
