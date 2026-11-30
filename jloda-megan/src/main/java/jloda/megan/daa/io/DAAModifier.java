/*
 * DAAModifier.java Copyright (C) 2026 Daniel H. Huson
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


import java.io.File;
import java.io.IOException;
import java.io.RandomAccessFile;
import java.util.Arrays;

/**
 * modifies a DAA file
 * <p>
 * The header does not say where a block lies in the file, this is the sum of the sizes of the blocks before it. So a block
 * must be written directly behind the last one that the header lists, and not simply at the end of the file, because a write that
 * failed, for example on a full disk, can have left bytes there. And the header is changed before something is
 * removed from the file, and after something has been added to it, so that at all times the blocks that it lists are there.
 * What follows the last block does no harm. It is cut off last, and it does not matter if this fails
 * Daniel Huson, 8.2105
 */
public class DAAModifier {
	/**
	 * remove all data added by MEGAN
	 */
	public static void removeAllMEGANData(String fileName) throws IOException {
		final var header = new DAAHeader(fileName);
		header.load();

		var changed = header.getReserved3() > 0;
		for (var i = 0; i < header.getBlockTypeRankArrayLength(); i++) {
			if (header.getBlockType(i).toString().startsWith("megan")) {
				clearBlock(header, i);
				changed = true;
			}
		}
		if (changed) {
			header.setReserved3(0);
			header.save();
			removeBytesAfterLastBlock(header);
		}
	}

	/**
	 * remove all classification data added by MEGAN (leaves ref annotations) from the header. The bytes stay in the file until
	 * something else is written there, or they are removed
	 */
	static void removeMEGANClassificationData(DAAHeader header) throws IOException {
		var hasMeganBlock = false;
		for (var i = 0; i < header.getBlockTypeRankArrayLength(); i++) {
			var type = header.getBlockType(i);
			if (type.toString().startsWith("megan") && !type.equals(BlockType.megan_ref_annotations))
				hasMeganBlock = true;
		}
		if (hasMeganBlock) {
			changeAndSave(header, () -> {
				for (var i = 0; i < header.getBlockTypeRankArrayLength(); i++) {
					var type = header.getBlockType(i);
					if (type.toString().startsWith("megan") && !type.equals(BlockType.megan_ref_annotations))
						clearBlock(header, i);
				}
			});
		}
	}

	/**
	 * replace a block. If this fails, then the previous block is put back
	 */
	public static void replaceBlock(DAAHeader header, BlockType blockType, byte[] bytes, int size) throws IOException {
		final var index = header.getIndexForBlockType(blockType);
		if (index == -1) {
			appendBlocks(header, blockType, new byte[][]{bytes}, new int[]{size});
			return;
		}
		if (index < header.getLastDefinedBlockIndex())
			throw new IOException("Can't replace block, not last");
		final var previous = DAAParser.getBlock(header, blockType);

		clearBlock(header, index); // only here. In the file, the block is listed until the new one has been written
		try {
			writeBlocks(header, new BlockType[]{blockType}, new byte[][]{bytes}, new int[]{size});
		} catch (Throwable ex) {
			header.setBlockTypeRank(index, BlockType.rank(blockType));
			header.setBlockSize(index, previous.length);
			try { // put back where it was, which needs no additional space
				writeBytes(header, header.getLocationOfBlockInFile(index), new byte[][]{previous}, new int[]{previous.length});
			} catch (IOException ex2) {
				ex.addSuppressed(ex2);
			}
			throw ex;
		} finally {
			removeBytesAfterLastBlock(header);
		}
	}

	/**
	 * add new blocks. If this fails, then none of them is added
	 */
	public static void appendBlocks(DAAHeader header, BlockType[] types, byte[][] blocks, int[] sizes) throws IOException {
		try {
			writeBlocks(header, types, blocks, sizes);
		} finally {
			removeBytesAfterLastBlock(header);
		}
	}

	/**
	 * append new blocks
	 */
	public static void appendBlocks(DAAHeader header, BlockType type, byte[][] blocks, int[] sizes) throws IOException {
		var types = new BlockType[blocks.length];
		Arrays.fill(types, type);
		appendBlocks(header, types, blocks, sizes);
	}

	/**
	 * writes blocks directly behind the last one, over whatever is there, and then adds them to the header
	 */
	static void writeBlocks(DAAHeader header, BlockType[] types, byte[][] blocks, int[] sizes) throws IOException {
		final var first = header.getLastDefinedBlockIndex() + 1;
		if (first + blocks.length > header.getBlockTypeRankArrayLength())
			throw new IOException("Can't add blocks, too many");

		writeBytes(header, getEndOfLastBlock(header), blocks, sizes);
		changeAndSave(header, () -> {
			for (var i = 0; i < blocks.length; i++) {
				header.setBlockTypeRank(first + i, BlockType.rank(types[i]));
				header.setBlockSize(first + i, sizes[i]);
			}
		});
	}

	/**
	 * removes what follows the last block, if possible. Some file systems need space even for making a file shorter, such as APFS
	 */
	static void removeBytesAfterLastBlock(DAAHeader header) {
		final var file = new File(header.getFileName());
		final var end = getEndOfLastBlock(header);
		if (file.length() > end) {
			try (var raf = new RandomAccessFile(file, "rw")) {
				raf.setLength(end);
			} catch (IOException ex) {
				System.err.println("Warning: can't remove unused bytes at end of file: " + ex.getMessage());
			}
		}
	}

	/**
	 * writes to the given position of the file
	 */
	private static void writeBytes(DAAHeader header, long position, byte[][] bytes, int[] sizes) throws IOException {
		try (var raf = new RandomAccessFile(header.getFileName(), "rw")) {
			if (raf.length() < position)
				throw new IOException("DAA file is truncated: " + header.getFileName());
			raf.seek(position);
			for (var i = 0; i < bytes.length; i++)
				raf.write(bytes[i], 0, sizes[i]);
		}
	}

	private static long getEndOfLastBlock(DAAHeader header) {
		return header.computeBlockStart(header.getBlockTypeRankArrayLength());
	}

	private static void clearBlock(DAAHeader header, int index) {
		header.setBlockTypeRank(index, BlockType.rank(BlockType.empty));
		header.setBlockSize(index, 0L);
	}

	/**
	 * changes the blocks listed in the header and saves the header. If it can't be saved, then the change is undone, so that
	 * the header goes on to list what is in the file
	 */
	private static void changeAndSave(DAAHeader header, Runnable change) throws IOException {
		final var n = header.getBlockTypeRankArrayLength();
		final var typeRanks = new byte[n];
		final var sizes = new long[n];
		for (var i = 0; i < n; i++) {
			typeRanks[i] = header.getBlockTypeRank(i);
			sizes[i] = header.getBlockSize(i);
		}
		change.run();
		try {
			header.save();
		} catch (IOException ex) {
			for (var i = 0; i < n; i++) {
				header.setBlockTypeRank(i, typeRanks[i]);
				header.setBlockSize(i, sizes[i]);
			}
			throw ex;
		}
	}
}
