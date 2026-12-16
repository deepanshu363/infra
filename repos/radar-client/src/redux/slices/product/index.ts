import { createSlice, PayloadAction } from '@reduxjs/toolkit';
import { FavoriteProductPayload, ProductState } from './types';

export const initialState: ProductState = {
  // The id of the product
  // for the currently active route
  // or 0 if we don't have it
  id: 0,
  // The short name of the product
  // for the currently active route
  name: '',
  // Whether the data is loading
  fetching: false,
  // The error that occurred while fetching data
  error: '',
  // Whether we are managing the favorite status of the product
  managing: false,
  // Whether we are disabling the currently selected product
  disabling: false,
};

/**
 * This slice helps map a product's short name
 * to the corresponding id.
 *
 * @see `useProductId()` hook
 * @see `WithProductId` component
 */
export const slice = createSlice({
  name: 'product',
  initialState,
  reducers: {
    SET_NO_PRODUCT: state => {
      state.id = 0;
      state.name = '';
      state.error = '';
    },
    FETCH_PRODUCT_ID: (state, action: PayloadAction<string>) => {
      state.id = 0;
      state.name = action.payload;
      state.fetching = true;
      state.error = '';
    },
    FETCH_PRODUCT_ID_FULFILLED: (state, action: PayloadAction<number>) => {
      state.id = action.payload;
      state.fetching = false;
    },
    FETCH_PRODUCT_ID_REJECTED: (state, action: PayloadAction<string>) => {
      state.fetching = false;
      state.error = action.payload;
    },
    TOGGLE_FAVORITE: (state, _: PayloadAction<FavoriteProductPayload>) => {
      state.managing = true;
    },
    TOGGLE_FAVORITE_FULFILLED: (state, _: PayloadAction<FavoriteProductPayload>) => {
      state.managing = false;
    },
    TOGGLE_FAVORITE_REJECTED: (state, _: PayloadAction<string>) => {
      state.managing = false;
    },
    DISABLE_PRODUCT: state => {
      state.disabling = true;
    },
    DISABLE_PRODUCT_FULFILLED: state => {
      state.disabling = false;
    },
    DISABLE_PRODUCT_REJECTED: (state, _: PayloadAction<string>) => {
      state.disabling = false;
    },
  },
});

export const {
  SET_NO_PRODUCT,
  FETCH_PRODUCT_ID,
  FETCH_PRODUCT_ID_FULFILLED,
  FETCH_PRODUCT_ID_REJECTED,
  TOGGLE_FAVORITE,
  TOGGLE_FAVORITE_FULFILLED,
  TOGGLE_FAVORITE_REJECTED,
  DISABLE_PRODUCT,
  DISABLE_PRODUCT_FULFILLED,
  DISABLE_PRODUCT_REJECTED,
} = slice.actions;

export default slice.reducer;
