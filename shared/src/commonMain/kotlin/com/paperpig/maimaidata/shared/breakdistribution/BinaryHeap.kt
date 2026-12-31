package com.paperpig.maimaidata.shared.breakdistribution

/**
 * Pure Kotlin binary min-heap replacing JVM `java.util.PriorityQueue` for KMP compatibility.
 */
internal class BinaryHeap<T>(
    private val comparator: Comparator<T>
) {
    private val items = ArrayList<T>()

    val size: Int
        get() = items.size

    fun isNotEmpty(): Boolean = items.isNotEmpty()

    fun add(element: T) {
        items.add(element)
        siftUp(items.lastIndex)
    }

    fun remove(): T {
        if (items.isEmpty()) throw NoSuchElementException("Heap is empty")
        val top = items[0]
        val last = items.removeAt(items.lastIndex)
        if (items.isNotEmpty()) {
            items[0] = last
            siftDown(0)
        }
        return top
    }

    private fun siftUp(startIndex: Int) {
        var index = startIndex
        val element = items[index]
        while (index > 0) {
            val parentIndex = (index - 1) ushr 1
            val parent = items[parentIndex]
            if (comparator.compare(element, parent) >= 0) break
            items[index] = parent
            index = parentIndex
        }
        items[index] = element
    }

    private fun siftDown(startIndex: Int) {
        var index = startIndex
        val element = items[index]
        val half = items.size ushr 1
        while (index < half) {
            var childIndex = (index shl 1) + 1
            var child = items[childIndex]
            val rightIndex = childIndex + 1
            if (rightIndex < items.size && comparator.compare(items[rightIndex], child) < 0) {
                childIndex = rightIndex
                child = items[rightIndex]
            }
            if (comparator.compare(element, child) <= 0) break
            items[index] = child
            index = childIndex
        }
        items[index] = element
    }
}
