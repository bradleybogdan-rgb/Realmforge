Realmforge Calling Catalog Sync – development-branch overlay

SOURCE: User-provided Realmforge 1.6.2-lich.5 JAR.

This archive contains ONLY the two authored skill-catalog JSON resources extracted unmodified from the JAR. It does NOT include Java source or playable Lich/Lycanthrope implementations.

To use with the GitHub draft branch feature/dragonborn-wyrmheart-v01:
  1. Review PR #42 and ensure the branch includes the ledger Calling Catalog bridge and renderer.
  2. Extract these files at the same relative path into your project root (src/main/resources/assets/...).
  3. Run the Gradle build with Java 21; the Ledger can then read and display the authored catalogs as previews.
  4. Before releasing/merging, obtain the complete matching Gradle source tree for 1.6.2-lich.5 (and later builds), reconcile it, and verify dedicated Lich and Lycanthrope UIs and functionality.

Do not confuse catalogue display with live playable abilities. Neither the updated models nor the newer Lich/Lycanthrope gameplay classes can be reconstructed from these JSON files.

No worldgen or structure changes are included.
