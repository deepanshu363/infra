from .radar import createJobsForProduct

def configureJobs(environment, product, skip=False, reconfigure=False):
  """Configures jobs associated with a product
  and sets them up in radar

  Parameters:
  environment (str): The orbit environment
  product (str): The orbit product name
  skip (bool): Whether to skip jobs creation
  """
  if skip or reconfigure:
    print('Skipping jobs creation...')
    return
  if product is None:
    print('No product to configure jobs...')
    return
  print('Configuring jobs...')
  response = createJobsForProduct(environment, product)
  print('Jenkins returned status {}'.format(response))
