# Contributing to the project

This document describes the rules for people working on the project.
Coding agents should also observe these rules.

- All changes are made in Git branches that do not correspond to main
- Git merges from branches to main are marked by a consecutive mergeNumber
  Therefore, recommendation: Branch names start with mergeNumber
    - The mergeNumber is assigned by the project owner
    - The mergeNumber determines the order in which merging to main takes place
        - Only merges with a mergeNumber that is 1 greater than that of the last merge are allowed
    - Changes are documented in folder doc/branches/\<mergeNumber>\-\<title>/
    - The commit to be merged is tagged with \<mergeNumber>\-\<title> (merge\-tag)
    - the mergeNumber has leading zeros,
        - If the mergeNumber becomes too large, the mergeNumbers of all
          already merged branches with another leading zero.
          that means
            - All folder names are adjusted (under update of all references)
            - All merge tags are adjusted (under update of all references)
    - For merging a branch to main, documentation is required in the folder doc/<branchenummer>branches/-<branchetitle>
      /HANDOFF.md
      this documentation HANDOFF\* falls under the category "logbook entries" (see below):  
      They may only be supplemented in content with comments, but not changed.   
      the name of newly created files outside of src referenced by HANDOFF.md (for example: plantuml),  
      must always start with HANDOFF\*. This also turns supplementary files into HANDOFF.md "log entries".  
      Only updating references is allowed to avoid dead links.
    - For any follow-up work that will arise after the merge, the following applies:  
      Follow-up tasks are described in doc/branches/<branchenummer>-<branchetitle>/FOLLOWUP.md.
      If follow-up work is completed, this will be noted there by reference to the documentation (HANDOFF.md)
      of the industry that carried out the follow-up work.
      Once all follow-up work is completed, FOLLOWUP.md is renamed to DONE.md (while updating all references to the
      file).
        - Recommendation: already in sectors where work is still ongoing, FOLLOWUP.md can be used as a project
          kickoff,  
          project planning and session handoffs can be used. At the beginning, a section on purpose/goal is enough.  
          Then a section on Plan/Steps is added, and
          Then it's about plan execution – possibly in circles with plan changes. FOLLOWUP.md is recommended as
          Session handoff to enable seamless continuation after interruption

- There is a category of documents that, regardless of the Git history, have a fixed historical project state
  should be reflected. This makes the project history roughly understandable without having to check out old revisions.
    - We call this the category "Log Entries"
    - For logbook entries, the following applies
        - The file may only be deleted by the project owner.
        - The file name may not be changed; only moving it to other folders is allowed.
        - Deletions within the file and content changes are not allowed. Instead, annotations are inserted.
            - Notes are inserted as a closed block (with a recognizable beginning and end), and
              are to be marked with the \<mergeNumber>\-\<title> of the merges making this insertion. The note
              is additionally marked by the timestamp of the change time (A timestamp of the later commit or merge is of
              course not possible).
        - Although content changes within the file are not allowed, references are considered exceptions:    
          References may and must be updated through mechanical refactoring to avoid dead links.
    - The category "Event Log Entries" includes all files whose names correspond to one of the following schemes:
        - HANDOFF\*
        - KI\*
        - ADR\*

- Project language is English. There is nothing in main that is in another language.  
  Everything written in other languages (comments and documentation) must therefore be translated into English before
  merging to main.

- In main, the project is consistent in all its components. Changes are complete
    - For merges to main, the change of main caused by the merge is therefore a complete change
        - So, with merge, it is ensured for each individual change that all implicit changes are also made.
          For example: A change in SRC is only applied together with the resulting updates to the overall project
          documentation in
          doc/architecture merged. a "post-documentation" of already merged changes by branches such as
          "004-documentLocks" and "009-document-architecture" are no longer appropriate.  
          The need to re-document must be avoided

### Merge number and branch naming

The merge number is assigned by the project owner when the branch
is created and is encoded in the branch name.

For example:

- feature/016-delete-any-node has merge number 016.
- feature/017-protocol-investigation has merge number 017.

The merge number must not be recalculated or inferred from Git
history, tags, or the current state of main.

Git history and merge tags are used only to verify that the
preceding merge has been completed before performing the next merge.

The assigned merge number remains unchanged throughout the
branch's lifetime.

## AVL terminology and visual notation

- [Naming and semantics inventory](avl/doc/naming-and-semantics.md): working inventory of code/documentation
  terminology, ambiguities, and review TODOs. Do not silently introduce synonyms or redefine established terms.
- [Graph and Thread notation legend](avl/doc/graph-and-thread-legend.md): visual conventions for AVL tree and thread
  storyboards; not a substitute for source-level protocol semantics.
