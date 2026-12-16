import { Message } from '../Common/Message';
import { ShowIf, ShowUnless } from '../Utility/Show';
import { WithChildrenProps } from '../Utility/WithChildrenProps';
import { WithLoading } from '../Utility/WithLoading';
import { useAppSelector } from '../../hooks/useSelector';

/**
 * Wrapper for product management pages.
 * Shows an error message, if the current route is for
 * an invalid product, otherwise renders the wrapped components.
 *
 * @param props The component props
 * @param props.children The wrapped components
 */
export const WithProductId = ({ children }: WithChildrenProps) => {
  const productId = useAppSelector(state => state.product.id);
  return (
    <WithLoading
      what="product"
      selector={state => state.product.fetching}
      error={state => state.product.error}
    >
      <ShowIf value={Boolean(productId)}>{children}</ShowIf>
      <ShowUnless value={Boolean(productId)}>
        <Message variant="danger" style={{ margin: 15 }}>
          Product not found!
        </Message>
      </ShowUnless>
    </WithLoading>
  );
};
