package dev.philiox.axiomaddons.mixin;

import com.moulberry.axiom.collections.list.IntrusiveLinkedElement;
import com.moulberry.axiom.collections.list.IntrusiveLinkedList;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/**
 * Fixes a crash of Axiom's Smooth Tool ("Tried to remove IntrusiveLinkedElement from list that doesn't contain it").
 *
 * mergeSplitPosition links the elements of the other list into this one and then calls other.clear(). But clear()
 * walks from the other list's old head through the merged chain and unlinks every element it meets, which are now
 * elements of this list. The next remove() of such an element during the same stroke throws. After the merge the
 * other list only has to forget its elements, so it is emptied without touching them.
 */
@Mixin(value = IntrusiveLinkedList.class, remap = false)
public abstract class IntrusiveLinkedListMixin {

    @Shadow
    private int modCount;
    @Shadow
    private int size;
    @Shadow
    private IntrusiveLinkedElement<?> head;
    @Shadow
    private IntrusiveLinkedElement<?> tail;

    @Redirect(method = "mergeSplitPosition", at = @At(value = "INVOKE",
        target = "Lcom/moulberry/axiom/collections/list/IntrusiveLinkedList;clear()V"))
    private void philiox$forgetMerged(IntrusiveLinkedList<?> other) {
        IntrusiveLinkedListMixin list = (IntrusiveLinkedListMixin) (Object) other;
        list.head = null;
        list.tail = null;
        list.size = 0;
        list.modCount++;
    }
}
