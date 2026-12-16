import { Col, Row } from 'react-bootstrap';
import { Message } from '../Common/Message';

/**
 * Contents of the Navigation filter help dialog
 */
export const Help = () => {
  return (
    <Row>
      <Col md={6}>
        <p>
          <strong>Simple</strong>
        </p>
        <p>
          Type in a keyword into in the{' '}
          <em>
            <code>Filter&hellip;</code>
          </em>{' '}
          input box and everything that it matches will be displayed.
        </p>
        <p>
          <strong>Hierarchical</strong>
        </p>
        <p>
          Type in multiple keywords and every branch in the hierarchy that matches all the keywords
          will be displayed.
        </p>
        <p>
          For example <code>orbit 0.0.0</code> will display all components in the <code>Orbit</code>{' '}
          product that have a <code>0.0.0</code> version.
        </p>
        <p>
          <strong>Compound</strong>
        </p>
        <p>
          Use commas <code>,</code> to combine filter predicates.
        </p>
        <p>
          For example <code>radar 3.0, radar 3.1</code> will display any components with versions{' '}
          <code>3.0</code> or <code>3.1</code> in the <code>Radar</code> product.
        </p>
        <p>
          <strong>Persistent</strong>
        </p>
        <p>
          The filter is saved into your browser's storage. It will remain saved until your browsing
          history is cleared.
        </p>
      </Col>
      <Col md={6}>
        <p>
          <strong>Notes</strong>
        </p>
        <Message variant="warning">
          Any filter predicate or its part must be at least 2 characters long, any single character
          predicates are ignored.
        </Message>
        <Message variant="info">
          Note that the filtering is lazy and stops searching deeper in the hierachy as soon as it
          finds a match. You can still expand further by clicking on a node.
        </Message>
        <Message variant="info" style={{ marginBottom: 0 }}>
          The filter is case insensitive and will search both the long item names (displayed in the
          UI) and the short item names (used in the URLs).
        </Message>
      </Col>
    </Row>
  );
};
