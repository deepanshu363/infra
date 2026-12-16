import { BuildLink } from '../../../../redux/slices/build/types';
import { createFullBuildUrl } from '../../../../utilities/build';
import { FaArrowLeft, FaArrowRight } from 'react-icons/fa';
import { HeaderButton, headerButtonStyle } from '../HeaderButton';
import { HOVER_OFF, HOVER_ON } from '../../../../redux/slices/common';
import { IconWithText } from '../HeaderButton/IconWithText';
import { Link } from 'wouter';
import { useAppSelector } from '../../../../hooks/useSelector';
import { useDispatch } from 'react-redux';
import capitalize from 'lodash/capitalize';

type OtherBuildProps = {
  name: 'previous' | 'next';
  link: BuildLink;
};

/**
 * Displays a link to the previous or next build.
 *
 * Only renders when the user is on the build page.
 */
export const OtherBuild = ({ name, link }: OtherBuildProps) => {
  const dispatch = useDispatch();
  const Icon = name === 'previous' ? FaArrowLeft : FaArrowRight;
  const fetching = useAppSelector(state => state.build.fetching);
  const location = useAppSelector(state => state.build.location);
  const hovered = useAppSelector(state => state.common.hovered[name]);
  const disabled = !link || fetching;
  if (!location) {
    return null;
  }
  let classes = '';
  if (disabled) {
    classes = 'bg-secondary bg-opacity-25 text-secondary';
  } else if (hovered) {
    classes = 'bg-secondary text-white';
  } else {
    classes = 'bg-secondary bg-opacity-50 text-white';
  }
  let to = '#';
  if (link) {
    to = createFullBuildUrl(
      location.product,
      location.component,
      location.version,
      link.Branch,
      link.BuildNumber,
    );
  }
  const title = capitalize(name) + ' build';
  const icon = <Icon style={{ fontSize: 16, margin: 8 }} />;
  if (disabled) {
    return (
      <HeaderButton disabled={true} name={name} title={title} onClick={() => void 0}>
        {icon}
      </HeaderButton>
    );
  } else {
    return (
      <div
        style={{ display: 'flex', alignSelf: 'center' }}
        onMouseEnter={() => dispatch(HOVER_ON(name))}
        onMouseLeave={() => dispatch(HOVER_OFF(name))}
      >
        <Link
          to={to}
          className={classes}
          style={{ ...headerButtonStyle, width: hovered ? undefined : 32 }}
        >
          <IconWithText title={title}>{icon}</IconWithText>
        </Link>
      </div>
    );
  }
};
