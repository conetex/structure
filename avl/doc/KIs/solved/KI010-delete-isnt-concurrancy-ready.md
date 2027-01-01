es gibt kein wirkliches pfad-invalidieren in dieser avl-tree implementierung.
der hintergrund ist folgender:
durch rotationen werden pfade zwischen wurzel und blatt geändert.
für die suche im baum würde dies bedeuten:
solange irgendwo rotiert werden könnte, betrete die wurzel nicht (sperren an der wurzel).
oder
falls irgendwo rotiert wurde, brich die suche ab und starte neu (wiederversuch an der wurzel).
beides führt zu schlechter performance.
daher war die überlegung:
auch wenn rotationen pfade verändern, so bleiben teile davon trotzdem nutzbar.
konkreter: ein insert, der bereits tief in einem teilbaum operiert, kann sich durchaus im richtigen teilbaum befinden.
auch wenn er auf einem pfad gewandert war, dessen erster teil inzwischen nicht mehr existiert (invalide geworden ist)
erreicht er trotzdem das ziel.
Die aktuelle implementierung versucht daher folgende strategie:

1. betrete keinen knoten, der auf dem gerade der für struktur-schreiben gelockt ist. also sowas wie:
   if ((currentVersion & 1L) != 0L) {
   AbstractTree.retryNodeBusy (++insertRetryCount);
   continue;
   }
2. checke den knoten, den du gerade nach unten durchwandert hast, ob er inzwischen rotiert wurde, so dass du im falschen
   teilbaum bist.
   falls dies der fall ist, gehe zurück nach oben zu dem teil des pfades der noch valide ist (RecoveryAnchor). also
   sowas wie:
   if (AbstractTree.structureVersionOf (state.expectedParent) != state.expectedParentVersion) {
   AbstractTree.retryEdgeChanged (++insertRetryCount);
   AbstractTree.OptimisticTraversalAnchor<K, V> anchor = AbstractTree.findRecoveryAnchor (...);
   ...
   state.applyRecoveredAnchor (anchor);
   continue;
   }
   Die tatsächliche Umsetzung dieser an sich einfachen Strategie ist etwas komplexer.
   Die Strategie ist im aktuellen Code nicht mehr gut erkennbar.
   Aber im Kern ist sie gültig.

diese Strategie (implementiert in "optimisticSearch") wird sowohl von Insert, als auch von Delete
für die erste Phase genutzt (auffinden des Knotens, an dem wir die finale schreibopertion insert/update/delete machen).

Das Problem ist aus meiner sicht, dass sie nur geeignet ist, mit lokal zusammenhängenden Strukturänderungen umzugehen -
also rotationen.
delete ist keine zusammenhängende strukturänderung -  
der zu löschende knoten wird durch den kleinsten knoten im rechten teilbaum (extrem) ersetzt -
der ersetzende Extrem-Knoten liegt beliebig weit weg vom zum ersetzenden knoten (zu löschender knoten).

momentan implementierte Schnellschusslösung:
Damit nun insert trotz paralleler löschung funktioniert, habe ich kurzerhand die referenzen removedLeft und removedRight
eingeführt.
Sie zeigen auf den ersetzenden Knoten (einstig Extrem), der durch bei der delete Operation den platz des gelöschten
Knotens eingenommen hatte.
trifft insert auf eine solche Referenz in dem blatt unter das es einfügen mag, so geht es zurück und sucht erneut.
der ersetzende Knoten wäre fürs nach oben zurückgehen der geeignete RecoveryAnchor, aber momentan gibt es nur eine
vereinfachende implementierung,
die einen restart der suche an der wurzel macht.

ich hatte übersehen, dass diese Schnellschusslösung auch für Delete selber umgesetzt werden muss.
ich hatte übersehen, dass diese Schnellschusslösung auch für Search umgesetzt werden muss -
ich glaube, dass ein ersetzender Knoten momentan nicht gefunden wird von such-operationen, die vor der ersetzung
starteten und die nun bereits unterhalb des ersetzten (gelöschten) knotens operieren.

Meine erste Frage ist, ob das möglich ist.
Meine zweite Frage ist, wie tragfähig die Schnellschusslösung ist.
Meine dritte Frage ist, ob es effiziente alternative Strategien gibt, die für search (also auch für die erste phase von
insert/update/delete) den nächst möglichst nahen RecoveryAnchor nutzen.
