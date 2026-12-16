import { epicTester } from '../../../test/epicTester';
import { FETCH_DOCKER_NODES } from '../../slices/docker';
import { FETCH_PRODUCTS } from '../../slices/launchpad';
import { loadNodesEpic, loadProductsEpic } from './loadFormDataEpics';
import { SHOW_EDIT_DOCKER_IMAGE_MODAL } from '../../slices/modals';

epicTester({ loadProductsEpic }, [
  {
    name: `map from SHOW_EDIT_DOCKER_IMAGE_MODAL to FETCH_PRODUCTS`,
    hot: ['a', { a: SHOW_EDIT_DOCKER_IMAGE_MODAL({} as any) }],
    output: ['a', { a: FETCH_PRODUCTS() }],
    state: { launchpad: { products: [] } },
  },
  {
    name: `not map from SHOW_EDIT_DOCKER_IMAGE_MODAL to FETCH_PRODUCTS`,
    hot: ['a', { a: SHOW_EDIT_DOCKER_IMAGE_MODAL({} as any) }],
    output: ['', {}],
    state: { launchpad: { products: [123] } },
  },
]);

epicTester({ loadNodesEpic }, [
  {
    name: `map from SHOW_EDIT_DOCKER_IMAGE_MODAL to FETCH_DOCKER_NODES`,
    hot: ['a', { a: SHOW_EDIT_DOCKER_IMAGE_MODAL({} as any) }],
    output: ['a', { a: FETCH_DOCKER_NODES() }],
    state: { docker: { nodes: [] } },
  },
  {
    name: `not map from SHOW_EDIT_DOCKER_IMAGE_MODAL to FETCH_DOCKER_NODES`,
    hot: ['a', { a: SHOW_EDIT_DOCKER_IMAGE_MODAL({} as any) }],
    output: ['', {}],
    state: { docker: { nodes: [123] } },
  },
]);
