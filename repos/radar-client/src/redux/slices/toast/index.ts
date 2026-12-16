import { createAction, createSlice, PayloadAction } from '@reduxjs/toolkit';
import { Toast, ToastMessage, ToastState } from './types';

export const initialState: ToastState = {
  data: [],
};

export const slice = createSlice({
  name: 'toast',
  initialState,
  reducers: {
    TOAST: (state, action: PayloadAction<Toast>) => {
      state.data.push(action.payload);
    },
    CLOSE_TOAST: (state, action: PayloadAction<number>) => {
      state.data = state.data.filter(toast => toast.id !== action.payload);
    },
    CLOSE_ALL_TOASTS: state => {
      state.data = [];
    },
  },
});

export const TOAST_INFO = createAction<ToastMessage>('toast/TOAST_INFO');
export const TOAST_SUCCESS = createAction<ToastMessage>('toast/TOAST_SUCCESS');
export const TOAST_ERROR = createAction<ToastMessage>('toast/TOAST_ERROR');

export const { TOAST, CLOSE_TOAST, CLOSE_ALL_TOASTS } = slice.actions;

export default slice.reducer;
