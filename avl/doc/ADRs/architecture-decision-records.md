# Architecture decision records

This directory contains architecture decisions for the project. Each architecture decision record (ADR) documents the context, decision, and consequences of a significant design choice.

## Records

- [Centralize AVL validation without coupling it to the test-node hierarchy](ADR001-test-validation-and-node-hierarchy.md)
- [Terminate insert repair at the first unchanged ancestor](ADR003-early-repair-termination.md)
- [Mark structure versions only while child pointers are written](ADR002-structural-marking-only-for-pointer-writes.md)
- [Reuse shared AVL repair for extreme-descendant deletion](ADR004-extreme-descendant-deletion-shares-repair.md)
- [Use successor transplant and range-shrink invalidation for arbitrary-key deletion](ADR005-arbitrary-key-delete-uses-successor-transplant-and-range-shrink.md)

## Adding a record

Create a Markdown file in this directory whose name starts with `ADR-`, and add it to the list above.
