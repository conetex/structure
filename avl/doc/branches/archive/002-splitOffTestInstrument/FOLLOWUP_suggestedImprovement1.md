Better return shape

Instead of passing an AtomicInteger, use a result object:

Java
record ValidationResult (int calculatedHeight, int errorCount) {
}

Then:

Java
static <K extends Comparable<K>, V> ValidationResult validate (AvlTree2mfr2.AbstractNode<K, V> node,
K min,
K max,
boolean skipBalance,
boolean printErrors) {
// ...
}

For today’s coarse separation, however, copying the existing signature into test support is acceptable. The
result-object cleanup can happen later.