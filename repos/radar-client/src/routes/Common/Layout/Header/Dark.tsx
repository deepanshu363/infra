import { HeaderButton } from '../HeaderButton';
import { INIT_DARK_THEME, SET_DARK_THEME } from '../../../../redux/slices/theme';
import { MdDarkMode, MdLightMode } from 'react-icons/md';
import { useAppSelector } from '../../../../hooks/useSelector';
import { useDispatch } from 'react-redux';
import { useEffect } from 'react';

/**
 * Button to switch the theme between light and dark
 * that is displays in the top right corner of the application.
 */
export const Dark = () => {
  const dispatch = useDispatch();
  const theme = useAppSelector(state => state.theme);
  const icon = theme ? (
    <MdDarkMode style={{ fontSize: 22, margin: 5 }} />
  ) : (
    <MdLightMode style={{ fontSize: 22, margin: 5 }} />
  );
  useEffect(() => {
    dispatch(INIT_DARK_THEME());
  }, []);
  return (
    <HeaderButton
      name="theme"
      title="Toggle theme"
      onClick={() => dispatch(SET_DARK_THEME(!theme))}
    >
      {icon}
    </HeaderButton>
  );
};
