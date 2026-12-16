using RadarBackend.Exceptions.impl;
using RadarBackend.Models.Output.CostCenter;
using RadarBackend.Repositories;

namespace RadarBackend.Services.impl
{
    public class CostCenterService(IMembershipRepository membershipRepository, IProductRepository productRepository) : ICostCenterService
    {
        /// <summary>
        /// Get the cost center details from the user or product
        /// </summary>
        /// <param name="buildSystemLogin">The build system login of the user</param>
        /// <param name="productShortName">The product short name</param>
        /// <returns>The cost center of the user or product</returns>
        public CostCenterDto GetCostCenter(string? buildSystemLogin, string productShortName)
        {
            //Check if it is possible to fetch Cost Center details from the user first
            if (!string.IsNullOrEmpty(buildSystemLogin))
            {
                var user = membershipRepository.GetUserByBuildSystemLogin(buildSystemLogin);
                if (user != null && user.CostCenter != null)
                {
                    return new CostCenterDto(user.CostCenter, user.BusinessGroup, user.BusinessUnit);
                }
            }
            //Check if we can fetch the cost center from the product
            var product = productRepository.GetProductByShortName(productShortName);
            if (product != null && product.CostCenter != null)
            {
                return new CostCenterDto(product.CostCenter, product.BusinessGroup, product.BusinessUnit);
            }
            throw new NotFoundException("Couldn't find the cost center details.");
        }
    }
}
