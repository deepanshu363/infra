import { createAction, createSlice, PayloadAction } from '@reduxjs/toolkit';

export const slice = createSlice({
  name: 'theme',
  initialState: false,
  reducers: {
    SET_DARK_THEME: (_, action: PayloadAction<boolean>) => action.payload,
  },
});

export const INIT_DARK_THEME = createAction('theme/INIT_DARK_THEME');

export const { SET_DARK_THEME } = slice.actions;

export default slice.reducer;
