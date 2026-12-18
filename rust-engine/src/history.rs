use crate::layer::{DirtyRect, Layer};

const MAX_HISTORY_STEPS: usize = 40;

#[derive(Clone, Debug)]
pub enum HistoryAction {
    PixelDelta {
        layer_id: u64,
        rect: DirtyRect,
        before: Vec<u8>,
        after: Vec<u8>,
    },
    AddLayer {
        index: usize,
        layer: Layer,
    },
    DeleteLayer {
        index: usize,
        layer: Layer,
    },
    MergeDown {
        upper_index: usize,
        upper_layer: Layer,
        lower_before: Vec<u8>,
        lower_after: Vec<u8>,
    },
}

#[derive(Debug, Default)]
pub struct HistoryStack {
    undo_stack: Vec<HistoryAction>,
    redo_stack: Vec<HistoryAction>,
}

impl HistoryStack {
    pub fn push(&mut self, action: HistoryAction) {
        self.redo_stack.clear();
        if self.undo_stack.len() >= MAX_HISTORY_STEPS {
            self.undo_stack.remove(0);
        }
        self.undo_stack.push(action);
    }

    pub fn pop_undo(&mut self) -> Option<HistoryAction> {
        self.undo_stack.pop()
    }

    pub fn push_redo(&mut self, action: HistoryAction) {
        self.redo_stack.push(action);
    }

    pub fn pop_redo(&mut self) -> Option<HistoryAction> {
        self.redo_stack.pop()
    }

    pub fn push_undo_direct(&mut self, action: HistoryAction) {
        if self.undo_stack.len() >= MAX_HISTORY_STEPS {
            self.undo_stack.remove(0);
        }
        self.undo_stack.push(action);
    }

    pub fn can_undo(&self) -> bool {
        !self.undo_stack.is_empty()
    }

    pub fn can_redo(&self) -> bool {
        !self.redo_stack.is_empty()
    }

    pub fn clear(&mut self) {
        self.undo_stack.clear();
        self.redo_stack.clear();
    }
}
