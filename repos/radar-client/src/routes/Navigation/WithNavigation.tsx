import SplitPane from 'react-split-pane';
import { Controls } from './Controls/Controls';
import { Filter } from './Controls/Filter';
import { Header } from '../Common/Layout/Header/Header';
import { Navigation } from './Navigation';
import { Options } from './Menu/Options';
import { ReactNode } from 'react';
import { SET_NAVIGATION_WIDTH } from '../../redux/slices/navigation';
import { Toggle } from './Toggle';
import { useAppSelector } from '../../hooks/useSelector';
import { useDispatch } from 'react-redux';
import { usePageSize } from '../../hooks/usePageSize';

type WithNavigationProps = {
  children: ReactNode;
};

const SplitPaneCast = SplitPane as any;

/**
 * Wraps any page component to include
 * the navigation and the main drop-down menu.
 *
 * @param props The props for the component
 * @param props.children The children elements to wrap
 */
export const WithNavigation = ({ children }: WithNavigationProps) => {
  const dispatch = useDispatch();
  const width = useAppSelector(state => state.navigation.width);
  const { top, height } = usePageSize();
  return (
    <div>
      <Header />
      <SplitPaneCast
        split="vertical"
        size={width}
        minSize={-1}
        maxSize={-1}
        pane1Style={{
          height,
          zIndex: 1000,
        }}
        pane2Style={{
          height,
          overflow: 'auto',
          zIndex: 2000,
        }}
        onDragFinished={(width: any) => dispatch(SET_NAVIGATION_WIDTH(width))}
        style={{
          top,
          height,
          width: '100vw',
        }}
      >
        <div className="bg-body">
          <Options location="navigation" />
          <Controls />
          <Filter />
          <Navigation />
        </div>
        <div
          className="bg-body"
          style={{
            position: 'relative',
            height,
            top: 0,
            left: 0,
            width: '100%',
          }}
        >
          <Options location="main-page" />
          <Toggle />
          <div
            style={{
              overflow: 'auto',
              position: 'absolute',
              height,
              top: 0,
              left: 0,
              width: '100%',
            }}
          >
            {children}
          </div>
        </div>
      </SplitPaneCast>
    </div>
  );
};
