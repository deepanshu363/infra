import { HeaderButton } from '../HeaderButton';
import { MdFavorite, MdRefresh } from 'react-icons/md';
import { TOGGLE_FAVORITE } from '../../../../redux/slices/product';
import { useAppSelector } from '../../../../hooks/useSelector';
import { useDispatch } from 'react-redux';

/**
 * A button to mark a product as favorite displayed
 * in the top right corner of the application.
 */
export const Favorite = () => {
  const dispatch = useDispatch();
  const product = useAppSelector(state => state.product.name);
  const favorite = useAppSelector(state =>
    Boolean(state.navigation.data.find(p => p.shortName == product)?.isFavorite),
  );
  const managing = useAppSelector(state => state.product.managing);
  const Icon = managing ? MdRefresh : MdFavorite;
  if (!product) {
    return null;
  }
  return (
    <HeaderButton
      disabled={managing}
      name="favorite"
      title="Toggle favorite product"
      onClick={() => dispatch(TOGGLE_FAVORITE({ ProductName: product, IsFavorite: !favorite }))}
    >
      <Icon
        className={managing ? 'icon-spin' : favorite ? 'text-danger' : ''}
        style={{ fontSize: 21, margin: 6.5 }}
      />
    </HeaderButton>
  );
};
