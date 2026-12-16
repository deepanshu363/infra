import { createSlice, PayloadAction } from '@reduxjs/toolkit';
import {
  getComponents,
  getVersions,
  mapComponentToForm,
  mapProductToForm,
  mapVersionToForm,
  sortMilestones,
  sortProducts,
} from './helpers';
import { LaunchpadState, Milestone, Product } from './types';
import { KeyValuePair } from '../../../types/kvp';
import {
  UPDATE_ACTIVE_FLAG_FULFILLED,
  UPDATE_CAN_KEEP_FULFILLED,
  UPDATE_VM_SIZE_FULFILLED,
} from '../products';

export const initialState: LaunchpadState = {
  // Whether the list of products is being loaded
  fetchingProducts: false,
  // Whether the list of milestones is being loaded
  fetchingMilestones: false,
  // The error that occurred while loading
  // the list of products or jobs
  error: '',
  // Whether any of the forms is being submitted
  managing: false,
  // Lists of existing items
  allProducts: [],
  products: [],
  components: [],
  versions: [],
  milestones: [],
  // Objects that hold the data for the forms
  product: mapProductToForm(),
  component: mapComponentToForm([], 0),
  version: mapVersionToForm(),
};

export const slice = createSlice({
  name: 'launchpad',
  initialState,
  reducers: {
    FETCH_PRODUCTS: state => {
      state.fetchingProducts = true;
      state.error = '';
    },
    FETCH_PRODUCTS_FULFILLED: (state, action: PayloadAction<Product[]>) => {
      state.fetchingProducts = false;
      state.allProducts = sortProducts(action.payload);
      state.products = state.allProducts.filter(p => p.Active);
      const product = state.products.find(p => p.ProductID.toString() === state.product.id);
      state.product = mapProductToForm(product);
      state.components = getComponents(product);
      const component = state.components.find(c => c.Id.toString() === state.component.id);
      state.versions = getVersions(product, component);
    },
    FETCH_PRODUCTS_REJECTED: (state, action: PayloadAction<string>) => {
      state.fetchingProducts = false;
      state.error = action.payload;
    },
    FETCH_MILESTONES: (state, _: PayloadAction<number>) => {
      state.fetchingMilestones = true;
      state.error = '';
    },
    FETCH_MILESTONES_FULFILLED: (state, action: PayloadAction<Milestone[]>) => {
      state.fetchingMilestones = false;
      state.milestones = sortMilestones(action.payload);
    },
    FETCH_MILESTONES_REJECTED: (state, action: PayloadAction<string>) => {
      state.fetchingMilestones = false;
      state.error = action.payload;
    },
    SET_PRODUCT: (state, action: PayloadAction<string>) => {
      const product = state.products.find(p => p.ProductID.toString() === action.payload);
      state.product = mapProductToForm(product);
      state.components = getComponents(product);
      state.component = mapComponentToForm(state.milestones, product ? product.ProductID : 0);
      state.versions = [];
      state.version = mapVersionToForm();
    },
    SET_PRODUCT_SHORT_NAME: (state, action: PayloadAction<string>) => {
      state.product.shortName = action.payload;
    },
    SET_PRODUCT_LONG_NAME: (state, action: PayloadAction<string>) => {
      state.product.longName = action.payload;
    },
    CREATE_PRODUCT: state => {
      state.managing = true;
    },
    CREATE_PRODUCT_FULFILLED: (state, action: PayloadAction<number>) => {
      state.managing = false;
      state.product.id = String(action.payload);
      state.component = mapComponentToForm(state.milestones, action.payload);
    },
    CREATE_PRODUCT_REJECTED: (state, _: PayloadAction<string>) => {
      state.managing = false;
    },
    UPDATE_PRODUCT: state => {
      state.managing = true;
      state.product.user_warned = false;
    },
    UPDATE_PRODUCT_WITH_CONFIRMATION: state => {
      state.managing = true;
      state.product.user_warned = true;
    },
    UPDATE_PRODUCT_PAUSED: state => {
      state.managing = false;
    },
    UPDATE_PRODUCT_FULFILLED: state => {
      state.managing = false;
    },
    UPDATE_PRODUCT_REJECTED: (state, _: PayloadAction<string>) => {
      state.managing = false;
    },
    SET_COMPONENT: (state, action: PayloadAction<string>) => {
      const component = state.components.find(c => c.Id.toString() === action.payload);
      state.component = mapComponentToForm(state.milestones, state.component.productId, component);
      const product = state.products.find(p => p.ProductID.toString() === state.product.id);
      state.versions = getVersions(product, component);
      state.version = mapVersionToForm();
    },
    SET_COMPONENT_SHORT_NAME: (state, action: PayloadAction<string>) => {
      state.component.shortName = action.payload;
    },
    SET_COMPONENT_LONG_NAME: (state, action: PayloadAction<string>) => {
      state.component.longName = action.payload;
    },
    SET_COMPONENT_WHITELISTING_MILESTONE: (state, action: PayloadAction<string>) => {
      state.component.whitelistingMilestone = Number(action.payload);
      const milestone = state.milestones.find(m => String(m.BuildMileStoneId) === action.payload);
      state.component.whitelistingPromotionState = milestone?.PromotionState ?? null;
    },
    ADD_WHITELIST_EXCLUSION: state => {
      state.component.whitelistingExclusions.push('');
    },
    UPDATE_WHITELIST_EXCLUSION: (state, action: PayloadAction<KeyValuePair<number, string>>) => {
      state.component.whitelistingExclusions[action.payload.Key] = action.payload.Value;
    },
    DELETE_WHITELIST_EXCLUSION: (state, action: PayloadAction<number>) => {
      state.component.whitelistingExclusions = state.component.whitelistingExclusions.filter(
        (_, index) => index !== action.payload,
      );
    },
    SET_COMPONENT_ACTIVE: (state, action: PayloadAction<boolean>) => {
      state.component.active = action.payload;
    },
    CREATE_COMPONENT: state => {
      state.managing = true;
    },
    CREATE_COMPONENT_FULFILLED: (state, action: PayloadAction<number>) => {
      state.managing = false;
      state.component.id = String(action.payload);
    },
    CREATE_COMPONENT_REJECTED: (state, _: PayloadAction<string>) => {
      state.managing = false;
    },
    UPDATE_COMPONENT: state => {
      state.managing = true;
    },
    UPDATE_COMPONENT_FULFILLED: state => {
      state.managing = false;
    },
    UPDATE_COMPONENT_REJECTED: (state, _: PayloadAction<string>) => {
      state.managing = false;
    },
    SET_VERSION: (state, action: PayloadAction<string>) => {
      const version = state.versions.find(c => c.ComponentID.toString() === action.payload);
      state.version = mapVersionToForm(version);
    },
    SET_VERSION_ACTIVE: (state, action: PayloadAction<boolean>) => {
      state.version.active = action.payload;
    },
    SET_VERSION_NEXT_BUILD_NUMBER: (state, action: PayloadAction<number | undefined>) => {
      state.version.nextBuildNumber = action.payload;
    },
    UPDATE_VERSION: state => {
      state.managing = true;
    },
    UPDATE_VERSION_FULFILLED: state => {
      state.managing = false;
    },
    UPDATE_VERSION_REJECTED: (state, _: PayloadAction<string>) => {
      state.managing = false;
    },
  },
  extraReducers: builder => {
    builder.addCase(UPDATE_CAN_KEEP_FULFILLED, (state, action) => {
      state.allProducts = state.allProducts.map(p => {
        if (p.ProductID === action.payload.ProductID) {
          p.CanKeepNodeOnFailure = action.payload.CanKeepNodeOnFailure;
        }
        return p;
      });
    });
    builder.addCase(UPDATE_VM_SIZE_FULFILLED, (state, action) => {
      state.allProducts = state.allProducts.map(p => {
        if (p.ProductID === action.payload.ProductID) {
          p.MaxVMSize = action.payload.MaxVMSize;
        }
        return p;
      });
    });
    builder.addCase(UPDATE_ACTIVE_FLAG_FULFILLED, (state, action) => {
      state.allProducts = state.allProducts.map(p => {
        if (p.ProductID === action.payload.ProductID) {
          p.Active = action.payload.Active;
        }
        return p;
      });
      state.products = state.allProducts.filter(p => p.Active);
    });
  },
});

export const {
  FETCH_PRODUCTS,
  FETCH_PRODUCTS_FULFILLED,
  FETCH_PRODUCTS_REJECTED,
  FETCH_MILESTONES,
  FETCH_MILESTONES_FULFILLED,
  FETCH_MILESTONES_REJECTED,
  SET_PRODUCT,
  SET_PRODUCT_SHORT_NAME,
  SET_PRODUCT_LONG_NAME,
  CREATE_PRODUCT,
  CREATE_PRODUCT_FULFILLED,
  CREATE_PRODUCT_REJECTED,
  UPDATE_PRODUCT,
  UPDATE_PRODUCT_PAUSED,
  UPDATE_PRODUCT_FULFILLED,
  UPDATE_PRODUCT_REJECTED,
  UPDATE_PRODUCT_WITH_CONFIRMATION,
  SET_COMPONENT,
  SET_COMPONENT_SHORT_NAME,
  SET_COMPONENT_LONG_NAME,
  SET_COMPONENT_WHITELISTING_MILESTONE,
  SET_COMPONENT_ACTIVE,
  CREATE_COMPONENT,
  CREATE_COMPONENT_FULFILLED,
  CREATE_COMPONENT_REJECTED,
  UPDATE_COMPONENT,
  UPDATE_COMPONENT_FULFILLED,
  UPDATE_COMPONENT_REJECTED,
  SET_VERSION,
  SET_VERSION_ACTIVE,
  SET_VERSION_NEXT_BUILD_NUMBER,
  UPDATE_VERSION,
  UPDATE_VERSION_FULFILLED,
  UPDATE_VERSION_REJECTED,
  ADD_WHITELIST_EXCLUSION,
  UPDATE_WHITELIST_EXCLUSION,
  DELETE_WHITELIST_EXCLUSION,
} = slice.actions;

export default slice.reducer;
