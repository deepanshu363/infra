import { Children, cloneElement, isValidElement } from 'react';
import { HashRouteProps } from './HashRoute';
import { HashTab } from './HashTab';
import { BaseLocationHook, Router } from 'wouter';
import { Tabs } from '../../Utility/Tabs';
import { titleToHash } from './helpers';
import { useHash } from 'react-use';

type HashRoutesProps = {
  children: React.ReactElement<HashRouteProps>[];
};

/**
 * Router that matches the hash part of the URL.
 * It will display a menu with all the available routes, as well as the first
 * child route that matches the current location's hash, the first valid child
 * if no matches were made or nothing if no child elements are available.
 *
 * @param props The component props
 * @param props.children The children elements to wrap
 */
export const HashRoutes = ({ children }: HashRoutesProps) => {
  if (children.length < 1) {
    return null;
  }
  const [current_hash] = useHash();
  // Default to the first child element
  let element: React.ReactElement<HashRouteProps> = children[0];
  // Try and match another child element based on the hash derived from it's title
  Children.forEach(children, child => {
    if (isValidElement(child)) {
      const hash = titleToHash(child.props.title);
      if (current_hash === hash) {
        // Found a match, we will display this element
        element = child;
      }
    }
  });
  return (
    <Router hook={useHash as BaseLocationHook}>
      <Tabs>
        {children.map((child, index) => (
          <HashTab
            key={index}
            title={child.props.title}
            subtitle={child.props.subtitle}
            item={child.props.item}
            active={element.props.title === child.props.title}
          />
        ))}
      </Tabs>
      {cloneElement(element)}
    </Router>
  );
};
