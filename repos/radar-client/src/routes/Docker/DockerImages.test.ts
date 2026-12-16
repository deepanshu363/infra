import { __wrap, helper } from '../../test/wrapper';
import { CREATE_DOCKER_IMAGE_API } from '../../redux/epics/docker/createImageEpic';
import { DELETE_DOCKER_IMAGE_API } from '../../redux/epics/docker/deleteImageEpic';
import { DockerImages } from './DockerImages';
import { expect } from 'vitest';
import { fireEvent, screen, waitFor } from '@testing-library/react';
import { UPDATE_DOCKER_IMAGE_API } from '../../redux/epics/docker/updateImageEpic';
import userEvent from '@testing-library/user-event';

__wrap({ DockerImages }, test => {
  test('should display no permissions message', async builder =>
    builder
      .params({ product: 'test_product_1' })
      .product(123)
      .execute(async () => {
        screen.getByText("You don't have permission to create, update or delete docker images.");
        expect(screen.queryByText('New')).not.toBeInTheDocument();
      }));

  test('should display error', async builder =>
    builder
      .params({ product: 'test_product_3' })
      .product(123)
      .execute(async () => {
        await waitFor(() => screen.getByText('An error occurred while loading docker images.'));
        screen.getByText('OOPS');
      }));

  test('should not display anything', async builder =>
    builder
      .params({ product: 'test_product_2' })
      .product(123)
      .permission(CREATE_DOCKER_IMAGE_API)
      .execute(async () => {
        screen.getByText('Loading docker images');
        await waitFor(() => screen.getByText('There are no docker images to display.'));
        expect(screen.getByText('New')).toBeInTheDocument();
      }));

  test('should display list of images', async builder =>
    builder
      .params({ product: 'test_product_1' })
      .product(123)
      .execute(async () => {
        await waitFor(() => screen.getByRole('table'));
        helper.tableSnapshot();
      }));

  test('should create docker image', async builder =>
    builder
      .params({ product: 'test_product_2' })
      .product(123)
      .permission(CREATE_DOCKER_IMAGE_API, UPDATE_DOCKER_IMAGE_API, DELETE_DOCKER_IMAGE_API)
      .execute(async () => {
        await waitFor(() => screen.getByText('New'));
        fireEvent.click(screen.getByText('New'));
        expect(screen.getByRole('heading').textContent).toBe('Create docker image');
        await waitFor(() => screen.getByText('Product'));
        fireEvent.change(screen.getByRole('textbox', { name: 'Image' }), {
          target: { value: 'test_image_1' },
        });
        fireEvent.change(screen.getByRole('textbox', { name: 'Labels' }), {
          target: { value: 'test_labels_1' },
        });
        await userEvent.selectOptions(
          screen.getByRole('combobox', { name: 'Node' }),
          screen.getByRole('option', { name: 'Default' }),
        );
        fireEvent.click(screen.getByRole('button', { name: 'OK' }));
        await waitFor(() =>
          screen.getByText('The selected docker image has been created successfully.'),
        );
        helper.textSnapshotByRole('alert');
        helper.tableSnapshot();
        fireEvent.click(screen.getByText('dismiss this notice'));
        expect(screen.queryByText('dismiss this notice')).not.toBeInTheDocument();
      }));

  test('should update docker image', async builder =>
    builder
      .params({ product: 'test_product_1' })
      .product(123)
      .permission(CREATE_DOCKER_IMAGE_API, UPDATE_DOCKER_IMAGE_API, DELETE_DOCKER_IMAGE_API)
      .execute(async () => {
        await waitFor(() => screen.getByRole('table'));
        fireEvent.click(screen.getAllByRole('cell')[1]);
        expect(screen.getByRole('heading').textContent).toBe('Edit docker image');
        await waitFor(() => screen.getByText('Product'));
        fireEvent.change(screen.getByRole('textbox', { name: 'Image' }), {
          target: { value: 'updated test image 1' },
        });
        fireEvent.change(screen.getByRole('textbox', { name: 'Labels' }), {
          target: { value: 'updated test labels 1' },
        });
        await userEvent.selectOptions(
          screen.getByRole('combobox', { name: 'Node' }),
          screen.getByRole('option', { name: 'Red Hat' }),
        );
        fireEvent.click(screen.getByRole('button', { name: 'OK' }));
        await waitFor(() =>
          screen.getByText('The selected docker image has been updated successfully.'),
        );
        helper.textSnapshotByRole('alert');
        helper.tableSnapshot();
      }));

  test('should delete docker image', async builder =>
    builder
      .params({ product: 'test_product_1' })
      .product(123)
      .permission(DELETE_DOCKER_IMAGE_API)
      .execute(async () => {
        await waitFor(() => screen.getByRole('table'));
        const buttons = screen.getAllByRole('button', { name: 'delete' });
        expect(buttons.length).toBe(2);
        fireEvent.click(buttons[0]);
        expect(screen.getByRole('heading').textContent).toBe('Delete docker image');
        fireEvent.click(screen.getByRole('button', { name: 'OK' }));
        await waitFor(() =>
          screen.getByText('The selected docker image has been deleted successfully.'),
        );
      }));
});
