/*
 * UpdateItemList.java Copyright (C) 2026 Daniel H. Huson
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
package jloda.megan.data;

import java.io.IOException;
import java.util.*;

/**
 * list of necessary updates to RMA file
 * Daniel Huson, 1.2009
 */
public class UpdateItemList extends LinkedList<UpdateItem> {
	private final int numberOfClassifications;
	private final Map<Integer, UpdateItem>[] first;
	private final Map<Integer, UpdateItem>[] last;
	private final Map<Integer, Float>[] weights;
	// the totals are accumulated here, in double: a float stops growing at 2^24 = 16,777,216 when 1 is added to
	// it, which capped the size of any class holding more reads than that. weights holds these totals as floats
	private final Map<Integer, Double>[] exactWeights;

	/**
	 * constructor
	 */
	@SuppressWarnings("unchecked")
	public UpdateItemList(int numberOfClassifications) {
		super();
		this.numberOfClassifications = numberOfClassifications;
		first = new HashMap[numberOfClassifications];
		last = new HashMap[numberOfClassifications];
		weights = new HashMap[numberOfClassifications];
		exactWeights = new HashMap[numberOfClassifications];
		for (int i = 0; i < numberOfClassifications; i++) {
			first[i] = new HashMap<>(1000000);
			last[i] = new HashMap<>(1000000);
			weights[i] = new HashMap<>(1000000);
			exactWeights[i] = new HashMap<>(1000000);
		}
	}

	/**
	 * add an item
	 */
	public void addItem(final long readUid, float readWeight, final int[] classIds) throws IOException {
		if (classIds.length != numberOfClassifications)
			throw new IOException("classIds has wrong length: " + classIds.length + ", should be: " + numberOfClassifications);
		final UpdateItem item = new UpdateItem(numberOfClassifications);
		item.setReadUId(readUid);
		add(item);

		if (readWeight == 0) {
			// throw new RuntimeException("Internal error: ReadWeight=0");
			readWeight = 1;
		}

		for (int i = 0; i < numberOfClassifications; i++) {
			final int id = classIds[i];
			if (id != 0) {
				item.setClassId(i, id);
				UpdateItem lastInClass = last[i].get(id);

				if (lastInClass == null) {
					first[i].put(id, item);
					last[i].put(id, item);
					setWeight(i, id, readWeight);
				} else {
					lastInClass.setNextInClassifaction(i, item);
					last[i].put(id, item);
					setWeight(i, id, exactWeights[i].get(id) + readWeight);
				}
			}
		}
	}

	/**
	 * get the weighted size of a class for a given classification
	 *
	 * @return size of class
	 */
	public float getWeight(int classificationId, int classId) {
		Float result = weights[classificationId].get(classId);
		return Objects.requireNonNullElse(result, 0f);
	}

	/**
	 * get the weighted size of a class as it was added up, without the rounding of getWeight
	 *
	 * @return size of class
	 */
	public double getExactWeight(int classificationId, int classId) {
		return exactWeights[classificationId].getOrDefault(classId, 0d);
	}

	private void setWeight(int classificationId, int classId, double weight) {
		this.exactWeights[classificationId].put(classId, weight);
		this.weights[classificationId].put(classId, (float) weight);
	}

	/**
	 * gets the mapping of class ids to sizes for a given classification
	 *
	 * @return class-id to size map
	 */
	public Map<Integer, Float> getClassIdToWeightMap(int classificationId) {
		return weights[classificationId];
	}

	/**
	 * get the first UpdateItem for a given classification and class
	 *
	 * @return first
	 */
	public UpdateItem getFirst(int classificationId, int classId) {
		return first[classificationId].get(classId);
	}

	/**
	 * set  the first UpdateItem for a given classification and class
	 */
	private void setFirst(int classificationId, int classId, UpdateItem item) {
		first[classificationId].put(classId, item);
	}

	/**
	 * get the last UpdateItem for a given classification and class
	 *
	 * @return first
	 */
	private UpdateItem getLast(int classificationId, int classId) {
		return last[classificationId].get(classId);
	}


	/**
	 * set the last UpdateItem for a given classification and class
	 */
	private void setLast(int classificationId, int classId, UpdateItem item) {
		last[classificationId].put(classId, item);
	}

	/**
	 * gets the set of class ids defined for a given classification
	 */
	public Set<Integer> getClassIds(int classificationId) {
		return first[classificationId].keySet();
	}

	/**
	 * remove the given class from the given classification
	 */
	private void removeClass(int classificationId, int classId) {
		first[classificationId].put(classId, null);
		first[classificationId].remove(classId);
		last[classificationId].put(classId, null);
		last[classificationId].remove(classId);
		weights[classificationId].put(classId, null);
		weights[classificationId].remove(classId);
		exactWeights[classificationId].remove(classId);
	}

	/**
	 * append the src class to the target class. The target chain is left UNSORTED: the caller must call
	 * {@link #sortChain} once per target after all merges, rather than paying a re-sort of the whole (growing)
	 * target on every merge — that re-sort was ~30% of binning CPU on a short-read run.
	 */
	public void appendClass(int classificationId, int srcClassId, int tarClassId) {
		double newSize = exactWeights[classificationId].getOrDefault(srcClassId, 0d) + exactWeights[classificationId].getOrDefault(tarClassId, 0d);

		if (newSize > 0) {
			UpdateItem firstItemSrc = getFirst(classificationId, srcClassId);

			if (firstItemSrc == null) {
				System.err.println("Warning: srcClassId=" + srcClassId + ", tarClassId=" + tarClassId + " firstItemSrc=null");
				return;
			}

			// replace class for all elements in src class:
			UpdateItem item = firstItemSrc;
			while (item != null) {
				item.setClassId(classificationId, tarClassId);
				item = item.getNextInClassification(classificationId);
			}

			// rescan first and last items:

			UpdateItem firstItemTar = getFirst(classificationId, tarClassId);
			if (firstItemTar == null)
				setFirst(classificationId, tarClassId, firstItemSrc);

			UpdateItem lastItemTar = getLast(classificationId, tarClassId);
			if (lastItemTar != null)
				lastItemTar.setNextInClassifaction(classificationId, firstItemSrc);

			UpdateItem lastItemSrc = getLast(classificationId, srcClassId);
			setLast(classificationId, tarClassId, lastItemSrc);

			setWeight(classificationId, tarClassId, newSize);
			removeClass(classificationId, srcClassId);
			// the merged chain is deliberately left unsorted; the caller sorts each target once (see sortChain)
		}
	}

	/**
	 * sorts the chain of a class by read uid, so that its reads appear in the order in which they occur in the
	 * file (needed for sequential extraction). Call once per target after {@link #appendClass} has merged into
	 * it: appendClass no longer sorts, because re-sorting the whole growing target on every merge was ~30% of
	 * binning CPU on a short-read run.
	 */
	public void sortChain(int classificationId, int classId) {
		// sort all UpdateItems by readUid. Size the list to the chain and let it grow: this runs once per
		// min-support merge (tens of thousands of times on a short-read run), and a fixed 100000-capacity list
		// allocated ~800 KB every call — tens of GB of transient garbage, ~27% of the run's allocation by JFR.
		final ArrayList<UpdateItem> sorted = new ArrayList<>();

		UpdateItem item = getFirst(classificationId, classId);
		while (item != null) {
			sorted.add(item);
			item = item.getNextInClassification(classificationId);
		}
		sorted.sort(UpdateItem.getComparator());

		// re-build chain:
		UpdateItem first = null;
		UpdateItem prev = null;
		UpdateItem last = null;

		for (UpdateItem current : sorted) {
			if (first == null)
				first = current;
			if (prev != null)
				prev.setNextInClassifaction(classificationId, current);
			prev = current;
			last = current;
		}
		if (first != null)
			setFirst(classificationId, classId, first);
		if (last != null) {
			setLast(classificationId, classId, last);
			last.setNextInClassifaction(classificationId, null);
		}
	}
}
