import { useParams } from 'wouter';

export type ProductRouteParams = {
  product: string;
  component: string;
  version: string;
};

/**
 * Typed hook for retrieving route parameters for the Product pages.
 *
 * This includes Product, Builds and Build pages,
 * see App.tsx for routing informartion.
 */
export const useProductRouteParams = () => {
  const params = useParams<ProductRouteParams>();
  return {
    product: params.product ?? '',
    component: params.component ?? '',
    version: params.version ?? '',
  };
};

export type BuildRouteParams = {
  product: string;
  component: string;
  version: string;
  branch: string;
  build: string;
};

/**
 * Typed hook for retrieving route parameters for the Build pages.
 */
export const useBuildRouteParams = () => {
  const params = useParams<BuildRouteParams>();
  return {
    product: params.product ?? '',
    component: params.component ?? '',
    version: params.version ?? '',
    branch: params.branch ?? '',
    build: params.build ?? '',
  };
};
