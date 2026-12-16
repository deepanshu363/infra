import { CSSProperties, ReactNode, useLayoutEffect } from 'react';
import { usePageSize } from '../../../hooks/usePageSize';
import { useProductRouteParams } from '../../../hooks/useRouteParams';
import { useDispatch } from 'react-redux';
import { FETCH_PRODUCT_ID, SET_NO_PRODUCT } from '../../../redux/slices/product';
import { useAppSelector } from '../../../hooks/useSelector';

type PageProps = {
  children: ReactNode;
  style?: CSSProperties;
  minWidth: number;
};

/**
 * The wrapper for the main application content
 *
 * @param props The component props
 * @param props.children The children elements to wrap
 * @param props.style Optional CSS styles
 * @param props.minWidth The minimum page width
 */
export const Page = ({ children, style, minWidth }: PageProps) => {
  const dispatch = useDispatch();
  const { height } = usePageSize();
  const { product } = useProductRouteParams();
  const name = useAppSelector(state => state.product.name);
  useLayoutEffect(() => {
    if (name !== product) {
      if (!product) {
        // the hook was called outside a product route
        dispatch(SET_NO_PRODUCT());
      } else {
        // only dispatch when the product name in redux
        // does not match the product name
        // in the URL route params
        dispatch(FETCH_PRODUCT_ID(product));
      }
    }
  }, [dispatch, product, name]);
  return (
    <div
      style={{
        position: 'relative',
        display: 'flex',
        flexDirection: 'column',
        height,
        minWidth,
        ...style,
      }}
    >
      {children}
      <div style={{ width: '100%', paddingBottom: 1 }} />
    </div>
  );
};
