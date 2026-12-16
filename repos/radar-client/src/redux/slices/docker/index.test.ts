import { describe, expect, it } from 'vitest';
import reducer, {
  CREATE_DOCKER_IMAGE,
  CREATE_DOCKER_IMAGE_FULFILLED,
  CREATE_DOCKER_IMAGE_REJECTED,
  DELETE_DOCKER_IMAGE,
  DELETE_DOCKER_IMAGE_FULFILLED,
  DELETE_DOCKER_IMAGE_REJECTED,
  DISMISS_NOTICE,
  FETCH_DOCKER_IMAGES,
  FETCH_DOCKER_IMAGES_FULFILLED,
  FETCH_DOCKER_IMAGES_REJECTED,
  FETCH_DOCKER_NODES,
  FETCH_DOCKER_NODES_FULFILLED,
  FETCH_DOCKER_NODES_REJECTED,
  initialState,
  SET_DOCKER_IMAGE_BITS,
  SET_DOCKER_IMAGE_IMAGE,
  SET_DOCKER_IMAGE_LABELS,
  SET_DOCKER_IMAGE_NODE,
  SET_DOCKER_IMAGE_PRODUCT,
  UPDATE_DOCKER_IMAGE,
  UPDATE_DOCKER_IMAGE_FULFILLED,
  UPDATE_DOCKER_IMAGE_REJECTED,
} from '.';
import { SHOW_EDIT_DOCKER_IMAGE_MODAL } from '../modals';
import { DockerImage, DockerNode } from './types';

export const mockDockerImage: DockerImage = {
  Id: 123,
  Image: 'path/name:label',
  Labels: 'dummy_label',
  Is64Bit: true,
  NodeKey: 'centos',
  NodeName: 'Default',
  ProductName: 'Orbit',
  ProductId: 123,
};

const otherDockerImage: DockerImage = {
  ...mockDockerImage,
  Id: 456,
};

export const mockDockerNode: DockerNode = {
  DockerNodeId: 123,
  Key: 'centos',
  Name: 'Default',
  Description: 'dummy description',
};
const otherDockerNode: DockerNode = {
  DockerNodeId: 789,
  Name: 'Red Hat',
  Key: 'rhel',
  Description: 'Red Hat Entrerprise Linux',
};

describe('docker slice', () => {
  it('should return the initial state', () => {
    expect(reducer(undefined, { type: 'EMPTY' })).toEqual(initialState);
  });

  it('should handle FETCH_DOCKER_IMAGES', () => {
    expect(
      reducer(
        {
          ...initialState,
          fetchingImagesError: 'OOPS',
          product: 'DUMMY',
          images: [mockDockerImage],
        },
        FETCH_DOCKER_IMAGES('DUMMY'),
      ),
    ).toEqual({
      ...initialState,
      fetchingImages: true,
      product: 'DUMMY',
      images: [mockDockerImage],
    });
  });

  it('should handle FETCH_DOCKER_IMAGES with product change', () => {
    expect(
      reducer(
        { ...initialState, fetchingImagesError: 'OOPS', images: [mockDockerImage] },
        FETCH_DOCKER_IMAGES('DUMMY'),
      ),
    ).toEqual({ ...initialState, fetchingImages: true, product: 'DUMMY', images: [] });
  });

  it('should handle FETCH_DOCKER_IMAGES_FULFILLED', () => {
    expect(
      reducer(
        { ...initialState, fetchingImages: true },
        FETCH_DOCKER_IMAGES_FULFILLED([mockDockerImage]),
      ),
    ).toEqual({ ...initialState, images: [mockDockerImage] });
  });

  it('should handle FETCH_DOCKER_IMAGES_REJECTED', () => {
    expect(
      reducer({ ...initialState, fetchingImages: true }, FETCH_DOCKER_IMAGES_REJECTED('OOPS')),
    ).toEqual({ ...initialState, fetchingImagesError: 'OOPS' });
  });

  it('should handle CREATE_DOCKER_IMAGE', () => {
    expect(reducer(initialState, CREATE_DOCKER_IMAGE())).toEqual({
      ...initialState,
      managing: true,
    });
  });

  it('should handle CREATE_DOCKER_IMAGE_FULFILLED', () => {
    expect(
      reducer({ ...initialState, managing: true }, CREATE_DOCKER_IMAGE_FULFILLED(mockDockerImage)),
    ).toEqual({ ...initialState, images: [mockDockerImage], notice: true });
  });

  it('should handle CREATE_DOCKER_IMAGE_REJECTED', () => {
    expect(
      reducer({ ...initialState, managing: true }, CREATE_DOCKER_IMAGE_REJECTED('OOPS')),
    ).toEqual(initialState);
  });

  it('should handle UPDATE_DOCKER_IMAGE', () => {
    expect(reducer(initialState, UPDATE_DOCKER_IMAGE())).toEqual({
      ...initialState,
      managing: true,
    });
  });

  it('should handle UPDATE_DOCKER_IMAGE_FULFILLED', () => {
    expect(
      reducer(
        { ...initialState, managing: true, images: [mockDockerImage, otherDockerImage] },
        UPDATE_DOCKER_IMAGE_FULFILLED({ ...mockDockerImage, Labels: 'DUMMY' }),
      ),
    ).toEqual({
      ...initialState,
      images: [{ ...mockDockerImage, Labels: 'DUMMY' }, otherDockerImage],
      notice: true,
    });
  });

  it('should handle UPDATE_DOCKER_IMAGE_REJECTED', () => {
    expect(
      reducer({ ...initialState, managing: true }, UPDATE_DOCKER_IMAGE_REJECTED('OOPS')),
    ).toEqual(initialState);
  });

  it('should handle DELETE_DOCKER_IMAGE', () => {
    expect(reducer(initialState, DELETE_DOCKER_IMAGE(mockDockerImage))).toEqual({
      ...initialState,
      managing: true,
    });
  });

  it('should handle DELETE_DOCKER_IMAGE_FULFILLED', () => {
    expect(
      reducer(
        { ...initialState, managing: true, images: [mockDockerImage, otherDockerImage] },
        DELETE_DOCKER_IMAGE_FULFILLED(mockDockerImage),
      ),
    ).toEqual({ ...initialState, images: [otherDockerImage], notice: true });
  });

  it('should handle DELETE_DOCKER_IMAGE_REJECTED', () => {
    expect(
      reducer({ ...initialState, managing: true }, DELETE_DOCKER_IMAGE_REJECTED('OOPS')),
    ).toEqual(initialState);
  });

  it('should handle FETCH_DOCKER_NODES', () => {
    expect(reducer({ ...initialState, fetchingNodesError: 'OOPS' }, FETCH_DOCKER_NODES())).toEqual({
      ...initialState,
      fetchingNodes: true,
    });
  });

  it('should handle FETCH_DOCKER_NODES_FULFILLED', () => {
    expect(
      reducer(
        { ...initialState, fetchingNodes: true },
        FETCH_DOCKER_NODES_FULFILLED([mockDockerNode]),
      ),
    ).toEqual({ ...initialState, nodes: [mockDockerNode] });
  });

  it('should handle FETCH_DOCKER_NODES_REJECTED', () => {
    expect(
      reducer({ ...initialState, fetchingNodes: true }, FETCH_DOCKER_NODES_REJECTED('OOPS')),
    ).toEqual({ ...initialState, fetchingNodesError: 'OOPS' });
  });

  it('should handle SET_DOCKER_IMAGE_IMAGE', () => {
    expect(reducer(initialState, SET_DOCKER_IMAGE_IMAGE('DUMMY'))).toEqual({
      ...initialState,
      image: { ...initialState.image, Image: 'DUMMY' },
    });
  });

  it('should handle SET_DOCKER_IMAGE_LABELS', () => {
    expect(reducer(initialState, SET_DOCKER_IMAGE_LABELS('DUMMY'))).toEqual({
      ...initialState,
      image: { ...initialState.image, Labels: 'DUMMY' },
    });
  });

  it('should handle SET_DOCKER_IMAGE_LABELS', () => {
    expect(reducer(initialState, SET_DOCKER_IMAGE_BITS(false))).toEqual({
      ...initialState,
      image: { ...initialState.image, Is64Bit: false },
    });
  });

  it('should handle SET_DOCKER_IMAGE_PRODUCT', () => {
    expect(reducer(initialState, SET_DOCKER_IMAGE_PRODUCT('DUMMY'))).toEqual({
      ...initialState,
      image: { ...initialState.image, ProductName: 'DUMMY' },
    });
  });

  it('should handle SET_DOCKER_IMAGE_NODE valid node', () => {
    expect(
      reducer(
        { ...initialState, nodes: [mockDockerNode, otherDockerNode] },
        SET_DOCKER_IMAGE_NODE('rhel'),
      ),
    ).toEqual({
      ...initialState,
      nodes: [mockDockerNode, otherDockerNode],
      image: { ...initialState.image, NodeName: 'Red Hat', NodeKey: 'rhel' },
    });
  });

  it('should handle SET_DOCKER_IMAGE_NODE invalid node', () => {
    expect(reducer(initialState, SET_DOCKER_IMAGE_NODE('DUMMY'))).toEqual({
      ...initialState,
      image: { ...initialState.image, NodeName: '', NodeKey: '' },
    });
  });

  it('should handle DISMISS_NOTICE', () => {
    expect(reducer({ ...initialState, notice: true }, DISMISS_NOTICE())).toEqual(initialState);
  });

  it('should handle SHOW_EDIT_DOCKER_IMAGE_MODAL for create global image', () => {
    expect(
      reducer(
        { ...initialState, image: mockDockerImage },
        SHOW_EDIT_DOCKER_IMAGE_MODAL({ product: '', productId: 0 }),
      ),
    ).toEqual(initialState);
  });

  it('should handle SHOW_EDIT_DOCKER_IMAGE_MODAL for create product image', () => {
    expect(
      reducer(
        { ...initialState, image: mockDockerImage },
        SHOW_EDIT_DOCKER_IMAGE_MODAL({ product: 'DUMMY', productId: 123 }),
      ),
    ).toEqual({
      ...initialState,
      image: { ...initialState.image, ProductName: 'DUMMY', ProductId: 123 },
    });
  });

  it('should handle SHOW_EDIT_DOCKER_IMAGE_MODAL for edit image', () => {
    expect(
      reducer(
        initialState,
        SHOW_EDIT_DOCKER_IMAGE_MODAL({ product: '', productId: 0, image: mockDockerImage }),
      ),
    ).toEqual({ ...initialState, image: mockDockerImage });
  });
});
