import { Button } from 'react-bootstrap';
import { Component } from 'react';
import { ConfluenceLink } from './ConfluenceLink';
import { MdHome, MdRefresh } from 'react-icons/md';
import { Message } from './Message';
import { VerticallyCentered } from '../Utility/VerticallyCentered';
import { WithChildrenProps } from '../Utility/WithChildrenProps';

type ErrorBoundaryState = {
  error: Error | undefined;
};

/**
 * This component allows the display of an error message
 * when an uncaught `Error` occurs in one of its children
 * component, instead of failing to a blank screen.
 */
export class ErrorBoundary extends Component<WithChildrenProps, ErrorBoundaryState> {
  public state: ErrorBoundaryState = {
    error: undefined,
  };

  public static getDerivedStateFromError(error: Error): ErrorBoundaryState {
    return { error };
  }

  public render() {
    if (this.state.error) {
      return (
        <div>
          <div
            className="text-white bg-dark"
            style={{
              display: 'flex',
              fontSize: 22,
              fontWeight: 600,
              height: 47,
              padding: '10px 15px',
              textAlign: 'center',
            }}
          >
            <VerticallyCentered>Error</VerticallyCentered>
          </div>
          <div style={{ margin: 15 }}>
            <Message variant="danger" style={{ marginBottom: 10 }}>
              <p>An error has occurred&hellip;</p>
              <small>{this.state.error.message}</small>
            </Message>
            <Button
              variant="primary"
              onClick={() => window.location.reload()}
              style={{ marginRight: 10, marginBottom: 5 }}
            >
              <MdRefresh style={{ verticalAlign: -2 }} /> Reload current page
            </Button>
            <Button
              variant="primary"
              onClick={() => window.location.replace('/')}
              style={{ marginRight: 10, marginBottom: 5 }}
            >
              <MdHome style={{ verticalAlign: -2 }} /> Go to home page
            </Button>
            <hr />
            <ConfluenceLink icon url="CONTACT_US">
              If the error persists, click here to open a support ticket.
            </ConfluenceLink>
          </div>
        </div>
      );
    }
    return this.props.children;
  }
}
