import { createSlice, PayloadAction } from '@reduxjs/toolkit';
import { DockerImage, DockerNode, DockerState } from './types';
import { SHOW_EDIT_DOCKER_IMAGE_MODAL } from '../modals';

// We need a placeholder for the short name of a product.
// This needs to be a string, but not an actually a valid product name.
// We will map `null` to `🍍` on the way in and `🍍` to `null` on the way out.
export const EMPTY_PRODUCT_NAME = '🍍';

const newImage = {
  Id: 0,
  Image: '',
  Is64Bit: true,
  Labels: '',
  NodeKey: '',
  NodeName: '',
  ProductName: EMPTY_PRODUCT_NAME,
};

export const initialState: DockerState = {
  product: '',
  notice: false,
  image: newImage,
  managing: false,
  images: [],
  fetchingImages: false,
  fetchingImagesError: '',
  nodes: [],
  fetchingNodes: false,
  fetchingNodesError: '',
};

export const slice = createSlice({
  name: 'docker',
  initialState,
  reducers: {
    FETCH_DOCKER_IMAGES: (state, action: PayloadAction<string>) => {
      state.fetchingImages = true;
      state.fetchingImagesError = '';
      if (action.payload !== state.product) {
        state.images = [];
        state.product = action.payload;
      }
    },
    FETCH_DOCKER_IMAGES_FULFILLED: (state, action: PayloadAction<DockerImage[]>) => {
      state.fetchingImages = false;
      state.images = action.payload;
    },
    FETCH_DOCKER_IMAGES_REJECTED: (state, action: PayloadAction<string>) => {
      state.fetchingImages = false;
      state.fetchingImagesError = action.payload;
    },
    CREATE_DOCKER_IMAGE: state => {
      state.managing = true;
    },
    CREATE_DOCKER_IMAGE_FULFILLED: (state, action: PayloadAction<DockerImage>) => {
      state.managing = false;
      state.images.push(action.payload);
      state.notice = true;
    },
    CREATE_DOCKER_IMAGE_REJECTED: (state, _: PayloadAction<string>) => {
      state.managing = false;
    },
    UPDATE_DOCKER_IMAGE: state => {
      state.managing = true;
    },
    UPDATE_DOCKER_IMAGE_FULFILLED: (state, action: PayloadAction<DockerImage>) => {
      state.managing = false;
      state.images = state.images.map(image => {
        if (image.Id === action.payload.Id) {
          return action.payload;
        } else {
          return image;
        }
      });
      state.notice = true;
    },
    UPDATE_DOCKER_IMAGE_REJECTED: (state, _: PayloadAction<string>) => {
      state.managing = false;
    },
    DELETE_DOCKER_IMAGE: (state, _: PayloadAction<DockerImage>) => {
      state.managing = true;
    },
    DELETE_DOCKER_IMAGE_FULFILLED: (state, action: PayloadAction<DockerImage>) => {
      state.managing = false;
      state.images = state.images.filter(image => image.Id !== action.payload.Id);
      state.notice = true;
    },
    DELETE_DOCKER_IMAGE_REJECTED: (state, _: PayloadAction<string>) => {
      state.managing = false;
    },
    FETCH_DOCKER_NODES: state => {
      state.fetchingNodes = true;
      state.fetchingNodesError = '';
    },
    FETCH_DOCKER_NODES_FULFILLED: (state, action: PayloadAction<DockerNode[]>) => {
      state.fetchingNodes = false;
      state.nodes = action.payload;
    },
    FETCH_DOCKER_NODES_REJECTED: (state, action: PayloadAction<string>) => {
      state.fetchingNodes = false;
      state.fetchingNodesError = action.payload;
    },
    SET_DOCKER_IMAGE_IMAGE: (state, action: PayloadAction<string>) => {
      state.image.Image = action.payload;
    },
    SET_DOCKER_IMAGE_LABELS: (state, action: PayloadAction<string>) => {
      state.image.Labels = action.payload;
    },
    SET_DOCKER_IMAGE_PRODUCT: (state, action: PayloadAction<string>) => {
      state.image.ProductName = action.payload;
    },
    SET_DOCKER_IMAGE_NODE: (state, action: PayloadAction<string>) => {
      const node = state.nodes.find(n => n.Key === action.payload);
      if (node) {
        state.image.NodeKey = node.Key;
        state.image.NodeName = node.Name;
      } else {
        state.image.NodeKey = '';
        state.image.NodeName = '';
      }
    },
    SET_DOCKER_IMAGE_BITS: (state, action: PayloadAction<boolean>) => {
      state.image.Is64Bit = action.payload;
    },
    DISMISS_NOTICE: state => {
      state.notice = false;
    },
  },
  extraReducers: builder => {
    builder.addCase(SHOW_EDIT_DOCKER_IMAGE_MODAL, (state, action) => {
      state.image = action.payload.image ? { ...action.payload.image } : { ...newImage };
      if (!action.payload.image && action.payload.productId) {
        state.image.ProductId = action.payload.productId;
        state.image.ProductName = action.payload.product;
      }
    });
  },
});

export const {
  FETCH_DOCKER_IMAGES,
  FETCH_DOCKER_IMAGES_FULFILLED,
  FETCH_DOCKER_IMAGES_REJECTED,
  CREATE_DOCKER_IMAGE,
  CREATE_DOCKER_IMAGE_FULFILLED,
  CREATE_DOCKER_IMAGE_REJECTED,
  UPDATE_DOCKER_IMAGE,
  UPDATE_DOCKER_IMAGE_FULFILLED,
  UPDATE_DOCKER_IMAGE_REJECTED,
  DELETE_DOCKER_IMAGE,
  DELETE_DOCKER_IMAGE_FULFILLED,
  DELETE_DOCKER_IMAGE_REJECTED,
  FETCH_DOCKER_NODES,
  FETCH_DOCKER_NODES_FULFILLED,
  FETCH_DOCKER_NODES_REJECTED,
  SET_DOCKER_IMAGE_IMAGE,
  SET_DOCKER_IMAGE_LABELS,
  SET_DOCKER_IMAGE_PRODUCT,
  SET_DOCKER_IMAGE_NODE,
  SET_DOCKER_IMAGE_BITS,
  DISMISS_NOTICE,
} = slice.actions;

export default slice.reducer;
