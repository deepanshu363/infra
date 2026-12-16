import { Location } from '../redux/slices/builds/types';

/**
 * Creates a path to a route given its params
 *
 * @param params The route's params
 * @returns The path to the route
 */
export const makePath = ({ product, component, version }: Location) => {
  let path = '/Product/' + product;
  if (component) {
    path += '/Builds/' + component;
  }
  if (version) {
    path += '/' + encodeURIComponent(version);
  }
  return path;
};

/**
 * Creates a path to a product route given its children's params
 *
 * @param params The product route children's params
 * @returns The path to the product route
 */
export const makeProductPath = ({ product, component }: Location) => {
  if (component) {
    return `/Product/${product}`;
  }
};

/**
 * Creates a path to a component route given its children's params
 *
 * @param params The component route's children's params
 * @returns The path to the component route
 */
export const makeComponentPath = ({ product, component, version }: Location) => {
  if (component && version) {
    return `/Product/${product}/Builds/${component}`;
  }
};
