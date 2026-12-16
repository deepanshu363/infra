using System.ComponentModel.DataAnnotations;
using System.Reflection;
using System.Text;
using Microsoft.AspNetCore.Authorization;
using Microsoft.AspNetCore.Mvc;
using RadarBackend.Attributes;
using RadarBackend.Configuration;
using RadarBackend.Exceptions.impl;
using RadarBackend.Filters;
using RadarBackend.Libraries;
using RadarBackend.Models.Entities;
using RadarBackend.Models.Local.Membership;
using RadarBackend.Models.Local.Security;
using RadarBackend.Models.Output;
using RadarBackend.Models.Output.Membership;
using RadarBackend.Security;
using RadarBackend.Services;
using Swashbuckle.AspNetCore.Annotations;

namespace RadarBackend.Controllers
{
    /// <summary>
    /// Membership controller.
    /// </summary>
    [Route("api/[controller]")]
    [Produces("application/json")]
    public class MembershipController(
        IAuthenticationConfiguration authenticationConfiguration,
        IAuthService authService,
        IBackendHelper backendHelper,
        IClaimHandler claimHandler,
        IRadarConfiguration radarConfiguration,
        IFileUtils fileUtils,
        IJenkinsService jenkinsService,
        IMembershipService membershipService,
        IProductService productService,
        ISamlRequestWrapper samlRequestWrapper,
        ISamlResponseWrapper samlResponseWrapper,
        ITokenService tokenService,
        TimeProvider timeProvider
    ) : BaseController
    {
        /// <summary>
        /// Authentication for users.
        /// </summary>
        /// <param name="model">Log in model.</param>
        /// <returns>The JWT token.</returns>
        [HttpPost("Authenticate")]
        [AllowEveryone]
        [ValidateModelFilter]
        [ProducesResponseType(typeof(JsonWebToken), 200)]
        [SwaggerResponse(401, "Unauthorized.", typeof(ErrorResponse))]
        public JsonWebToken Authenticate([Required] LogInModel model)
        {
            var result = authService.AuthenticateUserLDAP(model.username, model.password);
            if (result == null)
            {
                // Didn't authenticate
                throw new UnauthorizedException(model.username);
            }
            var user = membershipService.EnsureUser(
                result.username,
                result.email,
                result.wwid,
                result.costCenter,
                result.businessGroup,
                result.businessUnit
            );
            return tokenService.GetToken(user.Id, user.Username, user.IsServiceAccount);
        }

        /// <summary>
        /// Authentication for public service accounts.
        /// </summary>
        /// <param name="model">Log in model.</param>
        /// <returns>The JWT token.</returns>
        [HttpPost("AuthenticateService")]
        [AllowEveryone]
        [ValidateModelFilter]
        [ProducesResponseType(typeof(JsonWebToken), 200)]
        [SwaggerResponse(401, "Unauthorized.", typeof(ErrorResponse))]
        public JsonWebToken AuthenticateService([Required] LogInModel model)
        {
            //Get the user
            var user = membershipService.GetUser(model.username);
            //Check if user actually exists
            if (user == null)
            {
                //If user does not exist then fail authentication
                throw new UnauthorizedException(model.username);
            }
            //Hash the passed in password
            var hashedPassword = authService.HashAndSaltPassword(model.password, user.Salt);
            //Compare the passed in hashed password to the password in the database
            if (hashedPassword != user.Password?.Trim())
            {
                //If password is incorrect then fail authentication
                throw new UnauthorizedException(model.username);
            }
            //Generate the jwt token
            membershipService.UpdateLastLogin(user.Username);
            return tokenService.GetToken(user.Id, user.Username, user.IsServiceAccount);
        }

        /// <summary>
        /// Refresh a previously issued JWT token.
        /// </summary>
        [Authorize]
        [HttpGet("RefreshToken")]
        [AllowEveryone]
        [ProducesResponseType(typeof(JsonWebToken), 200)]
        [SwaggerResponse(401, "Unauthorized.", typeof(ErrorResponse))]
        public JsonWebToken RefreshToken()
        {
            var username = claimHandler.GetLoggedInUsername();
            if (string.IsNullOrEmpty(username))
            {
                throw new UnauthorizedException(username);
            }
            else
            {
                membershipService.UpdateLastLogin(username);
            }
            var user = membershipService.GetUser(username)!;
            return tokenService.GetToken(user.Id, user.Username, user.IsServiceAccount);
        }

        /// <summary>
        /// Log out.
        /// </summary>
        [Authorize]
        [HttpPost("LogOut")]
        [AllowEveryone]
        [ProducesResponseType(204)]
        public void LogOut()
        {
            // Does nothing as it's not possible to invalidate an JWT token.
        }

        /// <summary>
        /// Get groups.
        /// </summary>
        /// <returns>
        /// The list of product groups and a list of user groups.
        /// </returns>
        [Authorize]
        [HttpGet("Groups")]
        public GroupCountsDto Groups() => membershipService.GetGroups();

        /// <summary>
        /// Get a group by id or name.
        /// </summary>
        /// <param name="groupId">The group id.</param>
        /// <param name="name">The group name.</param>
        /// <returns>
        /// The group.
        /// </returns>
        [Authorize]
        [HttpGet("Group")]
        [ProducesResponseType(typeof(GroupDto), 200)]
        [SwaggerResponse(404, "Group not found.", typeof(ErrorResponse))]
        public GroupDto Group(int? groupId = null, string? name = null)
        {
            GroupDto? group = null;
            if (groupId.HasValue)
            {
                group = membershipService.GetGroupById(groupId.Value);
            }
            if (name != null)
            {
                group = membershipService.GetGroupByName(name);
            }
            if (group == null)
            {
                throw new NotFoundException("Group not found.");
            }
            return group;
        }

        /// <summary>
        /// Create a new group.
        /// </summary>
        /// <param name="model">The group model.</param>
        [Authorize]
        [HttpPost("Group")]
        [ValidateModelFilter]
        [ProducesResponseType(typeof(IdDto), 200)]
        [SwaggerResponse(400, "Group already exists.", typeof(ErrorResponse))]
        public IdDto Group([Required] CreateGroupModel model)
        {
            model.name = model.name.Trim();

            //Check if the group exists
            var group = membershipService.GetGroupByName(model.name);
            if (group != null)
            {
                throw new AlreadyExistsException("group", model.name);
            }

            //Add permissions to the group
            var result = membershipService.SaveGroup(
                new Group
                {
                    Name = model.name,
                    IsRestricted = false,
                    CreatedBy = claimHandler.GetLoggedInUserId(),
                    CreatedOn = timeProvider.GetUtcNow().UtcDateTime,
                }
            );
            return new IdDto { Id = result };
        }

        /// <summary>
        /// Edit a group.
        /// </summary>
        /// <param name="model">The group model.</param>
        [Authorize]
        [HttpPost("EditGroup")]
        [ValidateModelFilter]
        [ProducesResponseType(204)]
        [SwaggerResponse(400, "Group already exists.", typeof(ErrorResponse))]
        [SwaggerResponse(400, "Group is restricted.", typeof(ErrorResponse))]
        [SwaggerResponse(404, "Group not found.", typeof(ErrorResponse))]
        public void EditGroup([Required] EditGroupModel model)
        {
            //Check if the group exists
            var group = membershipService.GetGroupById(model.groupId);
            if (group == null)
            {
                throw new NotFoundException("group", model.groupId);
            }
            else if (group.restricted)
            {
                throw new RestrictedGroupException(model.groupId);
            }

            //Trim the name and validate length
            model.name = model.name.Trim();
            //Check if the new name is avaiable
            var nameExists = membershipService.GetGroupByName(model.name);
            if (nameExists != null && nameExists.id != model.groupId)
            {
                throw new AlreadyExistsException("group", model.name);
            }
            //Edit the group
            membershipService.EditGroup(model.groupId, model.name, claimHandler.GetLoggedInUserId());
        }

        /// <summary>
        /// Delete a group.
        /// </summary>
        /// <param name="model">The group model.</param>
        [Authorize]
        [HttpPost("DeleteGroup")]
        [ValidateModelFilter]
        [ProducesResponseType(204)]
        [SwaggerResponse(400, "Group is restricted.", typeof(ErrorResponse))]
        [SwaggerResponse(404, "Group not found.", typeof(ErrorResponse))]
        public void DeleteGroup([Required] DeleteGroupModel model)
        {
            //Check if the group exists
            var group = membershipService.GetGroupById(model.groupId);
            if (group == null)
            {
                throw new NotFoundException("group", model.groupId);
            }
            else if (group.restricted)
            {
                throw new RestrictedGroupException(model.groupId);
            }
            //Remove permissions and users first
            membershipService.RemoveAllPermissionsFromGroup(model.groupId);
            membershipService.RemoveAllUsersFromGroup(model.groupId);
            //Delete the group
            membershipService.DeleteGroup(model.groupId);
        }

        /// <summary>
        /// Get a product group by id.
        /// </summary>
        /// <param name="groupId">The group id.</param>
        /// <returns>The product group.</returns>
        [Authorize]
        [HttpGet("ProductGroup")]
        [ProducesResponseType(typeof(ProductGroupDto), 200)]
        [SwaggerResponse(404, "Group not found.", typeof(ErrorResponse))]
        public ProductGroupDto ProductGroup([Required] int groupId)
        {
            var group = membershipService.GetProductGroupById(groupId);
            if (group == null)
            {
                throw new NotFoundException();
            }
            return group;
        }

        /// <summary>
        /// Create a new product group.
        /// </summary>
        /// <param name="model">The group model.</param>
        [Authorize]
        [HttpPost("ProductGroup")]
        [ValidateModelFilter]
        [ProducesResponseType(typeof(IdDto), 200)]
        [SwaggerResponse(400, "Group already exists.", typeof(ErrorResponse))]
        public IdDto ProductGroup([Required] CreateGroupModel model)
        {
            //Trim the name
            model.name = model.name.Trim();
            //Check if the group exists
            var group = membershipService.GetProductGroupByName(model.name);
            if (group != null)
            {
                throw new AlreadyExistsException("group", model.name);
            }
            //Add permissions to the group
            var result = membershipService.SaveProductGroup(
                new ProductGroup
                {
                    Name = model.name,
                    IsRestricted = false,
                    CreatedBy = claimHandler.GetLoggedInUserId(),
                    CreatedOn = timeProvider.GetUtcNow().UtcDateTime,
                }
            );
            return new IdDto { Id = result };
        }

        /// <summary>
        /// Edit a product group.
        /// </summary>
        /// <param name="model">The group model.</param>
        [Authorize]
        [HttpPost("EditProductGroup")]
        [ValidateModelFilter]
        [ProducesResponseType(204)]
        [SwaggerResponse(400, "Group already exists.", typeof(ErrorResponse))]
        [SwaggerResponse(400, "Group is restricted.", typeof(ErrorResponse))]
        [SwaggerResponse(404, "Group not found.", typeof(ErrorResponse))]
        public void EditProductGroup([Required] EditGroupModel model)
        {
            //Check if the group exists
            var group = membershipService.GetProductGroupById(model.groupId);
            if (group == null)
            {
                throw new NotFoundException($"group", model.groupId);
            }
            else if (group.restricted)
            {
                throw new RestrictedGroupException(model.groupId);
            }
            //Trim the name
            model.name = model.name.Trim();
            //Check if the new name is avaiable
            var nameExists = membershipService.GetProductGroupByName(model.name);
            if (nameExists != null && nameExists.id != model.groupId)
            {
                throw new AlreadyExistsException("group", model.name);
            }
            //Edit the group
            membershipService.EditProductGroup(model.groupId, model.name, claimHandler.GetLoggedInUserId());
        }

        /// <summary>
        /// Delete a product group.
        /// </summary>
        /// <param name="model">The group model.</param>
        [Authorize]
        [HttpPost("DeleteProductGroup")]
        [ValidateModelFilter]
        [ProducesResponseType(204)]
        [SwaggerResponse(400, "Group is restricted.", typeof(ErrorResponse))]
        [SwaggerResponse(404, "Group not found.", typeof(ErrorResponse))]
        public void DeleteProductGroup([Required] DeleteGroupModel model)
        {
            //Check if the group exists
            var group = membershipService.GetProductGroupById(model.groupId);
            if (group == null)
            {
                throw new NotFoundException("group", model.groupId);
            }
            else if (group.restricted)
            {
                throw new RestrictedGroupException(model.groupId);
            }
            //First delete any product group permissions and users
            membershipService.RemoveAllPermissionsFromProductGroup(model.groupId);
            membershipService.RemoveAllUsersFromProductGroup(model.groupId);
            //Delete the group
            membershipService.DeleteProductGroup(model.groupId);
        }

        /// <summary>
        /// Get the list of all users.
        /// </summary>
        /// <returns>
        /// The list of users.
        /// </returns>
        [Authorize]
        [HttpGet("Users")]
        public IEnumerable<UserDto> Users()
        {
            return membershipService.GetUsers();
        }

        /// <summary>
        /// Add users to a group.
        /// </summary>
        /// <param name="model">The group model.</param>
        [Authorize]
        [HttpPost("AddUsersToGroup")]
        [ValidateModelFilter]
        [ProducesResponseType(204)]
        [SwaggerResponse(400, "Invalid user.", typeof(ErrorResponse))]
        [SwaggerResponse(404, "Group not found.", typeof(ErrorResponse))]
        public void AddUsersToGroup([Required] UserGroupModel model)
        {
            var group = membershipService.GetGroupById(model.groupId);
            if (group == null)
            {
                throw new NotFoundException("group", model.groupId);
            }
            bool isSuccessful = membershipService.AddUsersToGroup(model.userIds, model.groupId, claimHandler.GetLoggedInUserId());
            if (!isSuccessful)
            {
                throw new BadRequestException("One or more of the user ids are invalid.");
            }
        }

        /// <summary>
        /// Remove users from a group.
        /// </summary>
        /// <param name="model">The group model.</param>
        [Authorize]
        [HttpPost("RemoveUsersFromGroup")]
        [ValidateModelFilter]
        [ProducesResponseType(204)]
        [SwaggerResponse(400, "Invalid user.", typeof(ErrorResponse))]
        [SwaggerResponse(404, "Group not found.", typeof(ErrorResponse))]
        public void RemoveUsersFromGroup([Required] UserGroupModel model)
        {
            var group = membershipService.GetGroupById(model.groupId);
            if (group == null)
            {
                throw new NotFoundException("group", model.groupId);
            }
            bool isSuccessful = membershipService.RemoveUsersFromGroup(model.userIds, model.groupId);
            if (!isSuccessful)
            {
                throw new BadRequestException("One or more of the user ids are invalid.");
            }
        }

        /// <summary>
        /// Get the list of all permissions.
        /// </summary>
        /// <returns>The list of permissions.</returns>
        [Authorize]
        [HttpGet("Permissions")]
        public IEnumerable<string> Permissions()
        {
            var permissions = new List<string>();
            foreach (var type in Assembly.GetExecutingAssembly().GetTypes())
            {
                if (type.IsClass && type.Namespace == "RadarBackend.Controllers" && type.IsSubclassOf(typeof(ControllerBase)))
                {
                    foreach (var method in type.GetMethods())
                    {
                        if (
                            method.IsPublic
                            && method.DeclaringType == type
                            && method.CustomAttributes.Select(x => x.AttributeType).Contains(typeof(HttpPostAttribute))
                        )
                        {
                            permissions.Add(type.Name + "/" + method.Name);
                        }
                    }
                }
            }
            return permissions.Select(p => p.ToLowerInvariant());
        }

        /// <summary>
        /// Add permissions to a group.
        /// </summary>
        /// <param name="model">The group model.</param>
        [Authorize]
        [HttpPost("AddPermissionsToGroup")]
        [ValidateModelFilter]
        [ProducesResponseType(204)]
        [SwaggerResponse(404, "Group not found.", typeof(ErrorResponse))]
        public void AddPermissionsToGroup([Required] PermissionGroupModel model)
        {
            var group = membershipService.GetGroupById(model.groupId);
            if (group == null)
            {
                throw new NotFoundException("group", model.groupId);
            }
            membershipService.AddPermissionsToGroup(model.permissions, model.groupId, claimHandler.GetLoggedInUserId());
        }

        /// <summary>
        /// Remove permissions from a group.
        /// </summary>
        /// <param name="model">The group model.</param>
        [Authorize]
        [HttpPost("RemovePermissionsFromGroup")]
        [ValidateModelFilter]
        [ProducesResponseType(204)]
        [SwaggerResponse(404, "Group not found.", typeof(ErrorResponse))]
        public void RemovePermissionsFromGroup([Required] PermissionGroupModel model)
        {
            //Check if the group exists
            var group = membershipService.GetGroupById(model.groupId);
            if (group == null)
            {
                throw new NotFoundException("group", model.groupId);
            }
            membershipService.RemovePermissionsFromGroup(model.permissions, model.groupId);
        }

        /// <summary>
        /// Get the list of users in a product.
        /// </summary>
        /// <param name="productId">The product id.</param>
        /// <returns>The list of users.</returns>
        [Authorize]
        [HttpGet("UsersInProduct")]
        public IEnumerable<ProductUserDto> UsersInProduct([Required] int productId) => membershipService.GetUsersInProduct(productId);

        /// <summary>
        /// Add users to a product.
        /// </summary>
        /// <param name="model">The group model.</param>
        [Authorize]
        [HttpPost("AddUsersToProduct")]
        [ValidateModelFilter]
        [ProductAction(AuthorizationArgumentsType.ProductIdInModel, "productId")]
        [ProducesResponseType(204)]
        [SwaggerResponse(400, "Invalid user.", typeof(ErrorResponse))]
        [SwaggerResponse(400, "Invalid server status.", typeof(ErrorResponse))]
        [SwaggerResponse(404, "Product not found.", typeof(ErrorResponse))]
        public void AddUsersToProduct([Required] UserProductModel model)
        {
            var product = productService.GetProductById(model.productId);
            if (product == null)
            {
                throw new NotFoundException("product", model.productId);
            }
            var status = productService.GetServerStatus(model.productId);
            if (status != "ready")
            {
                throw new InvalidServerStatusException(status);
            }
            else
            {
                var users = membershipService.GetLdapUsers(model.userIds);
                jenkinsService.UpdateUserRoles(product.ProductShortName, users, "product_user", true);
            }
            //Add users to the group
            bool isSuccessful = membershipService.AddUsersToProduct(model.userIds, model.productId, claimHandler.GetLoggedInUserId());
            if (!isSuccessful)
            {
                throw new BadRequestException("One or more of the user ids are invalid.");
            }
        }

        /// <summary>
        /// Remove users from a product.
        /// </summary>
        /// <param name="model">The group model.</param>
        [Authorize]
        [HttpPost("RemoveUsersFromProduct")]
        [ValidateModelFilter]
        [ProductAction(AuthorizationArgumentsType.ProductIdInModel, "productId")]
        [ProducesResponseType(204)]
        [SwaggerResponse(404, "Product not found.", typeof(ErrorResponse))]
        [SwaggerResponse(400, "Invalid user.", typeof(ErrorResponse))]
        [SwaggerResponse(400, "Invalid server status.", typeof(ErrorResponse))]
        public void RemoveUsersFromProduct([Required] UserProductModel model)
        {
            var product = productService.GetProductById(model.productId);
            if (product == null)
            {
                throw new NotFoundException("product", model.productId);
            }
            if (!membershipService.AdminWillExistAfterRemoval(model.productId, model.userIds))
            {
                throw new BadRequestException("Cannot remove the last administrator from the product.");
            }
            var status = productService.GetServerStatus(model.productId);
            if (status != "ready")
            {
                throw new InvalidServerStatusException(status);
            }
            else
            {
                var users = membershipService.GetLdapUsers(model.userIds);
                jenkinsService.UpdateUserRoles(product.ProductShortName, users, "product_user", false);
            }
            bool isSuccessful = membershipService.RemoveUsersFromProduct(model.userIds, model.productId);
            if (!isSuccessful)
            {
                throw new BadRequestException("One or more of the user ids are invalid.");
            }
        }

        /// <summary>
        /// Update a product group user.
        /// </summary>
        /// <param name="model">The group model.</param>
        [Authorize]
        [HttpPost("UpdateProductGroupUser")]
        [ValidateModelFilter]
        [ProductAction(AuthorizationArgumentsType.ProductIdInModel, "productId")]
        [ProducesResponseType(204)]
        [SwaggerResponse(400, "Invalid user.", typeof(ErrorResponse))]
        [SwaggerResponse(404, "Group not found.", typeof(ErrorResponse))]
        [SwaggerResponse(404, "Product not found.", typeof(ErrorResponse))]
        public void UpdateProductGroupUser([Required] UpdateProductUserModel model)
        {
            //Check if the group exists
            var group = membershipService.GetProductGroupById(model.groupId);
            if (group == null)
            {
                throw new NotFoundException("group", model.groupId);
            }
            //Check if product exists
            var product = productService.GetProductById(model.productId);
            if (product == null)
            {
                throw new NotFoundException("product", model.productId);
            }
            //Check if after updating the users there will still be at least one admin for the product
            if (!membershipService.AdminWillExistAfterUpdate(model.productId, model.userId))
            {
                throw new BadRequestException("Product must contain at least one administrator.");
            }
            //Add users to the group
            bool isSuccessful = membershipService.UpdateProductGroupUser(
                model.userId,
                model.productId,
                model.groupId,
                claimHandler.GetLoggedInUserId()
            );
            if (!isSuccessful)
            {
                throw new BadRequestException("The user does not belong to the product.");
            }
        }

        /// <summary>
        /// Add permissions to a product group.
        /// </summary>
        /// <param name="model">The group model.</param>
        [Authorize]
        [HttpPost("AddPermissionsToProductGroup")]
        [ValidateModelFilter]
        [ProducesResponseType(204)]
        [SwaggerResponse(404, "Group not found.", typeof(ErrorResponse))]
        public void AddPermissionsToProductGroup([Required] PermissionGroupModel model)
        {
            var group = membershipService.GetProductGroupById(model.groupId);
            if (group == null)
            {
                throw new NotFoundException("group", model.groupId);
            }
            membershipService.AddPermissionsToProductGroup(model.permissions, model.groupId, claimHandler.GetLoggedInUserId());
        }

        /// <summary>
        /// Remove permissions from a product group.
        /// </summary>
        /// <param name="model">The group model.</param>
        [Authorize]
        [HttpPost("RemovePermissionsFromProductGroup")]
        [ValidateModelFilter]
        [ProducesResponseType(204)]
        [SwaggerResponse(404, "Group not found.", typeof(ErrorResponse))]
        public void RemovePermissionsFromProductGroup([Required] PermissionGroupModel model)
        {
            var group = membershipService.GetProductGroupById(model.groupId);
            if (group == null)
            {
                throw new NotFoundException("group", model.groupId);
            }
            membershipService.RemovePermissionsFromProductGroup(model.permissions, model.groupId);
        }

        /// <summary>
        /// Get the permissions for the user that's logged in.
        /// </summary>
        /// <returns>The user permissions</returns>
        [Authorize]
        [HttpGet("LoggedInUserPermissions")]
        public UserPermissionsDto LoggedInUserPermissions()
        {
            int currentUserId = claimHandler.GetLoggedInUserId();
            //Get all Groups for the current user
            var groupUsers = membershipService.GetGroupsByUser(currentUserId);
            //Check if user is root
            var isUserRoot = groupUsers.Any(gu => gu.Group.Name == "ROOT");
            var groupPermissions = new List<string>();
            var listPG = new List<ProductPermissionsDto>();
            //If the user is root he has access to everything - no need to do anything else
            if (!isUserRoot)
            {
                //Get all group permissions as a list of strings
                groupPermissions = groupUsers.SelectMany(gu => gu.Group.GroupPermissions).Select(gp => gp.Permission).Distinct().ToList();
                //Get all product groups for the current user
                var productGroups = membershipService.GetProductGroupsByUserId(currentUserId);
                //Form an object for each including permissions and productIds related to the current user
                foreach (var pg in productGroups)
                {
                    listPG.Add(
                        new ProductPermissionsDto
                        {
                            name = pg.Name,
                            permissions = pg.ProductGroupPermissions.Select(pgp => pgp.Permission).ToList(),
                            productIds = pg
                                .ProductGroupUsers.Where(pgu => pgu.UserId == currentUserId)
                                .Select(pgu => pgu.ProductId)
                                .ToList(),
                        }
                    );
                }
            }
            return new UserPermissionsDto
            {
                isRoot = isUserRoot,
                global = groupPermissions,
                productGroups = listPG,
            };
        }

        /// <summary>
        /// Login request to SSO.
        /// </summary>
        /// <param name="returnUrl">The base64-encoded return URL.</param>
        /// <returns>A redirect to SSO login.</returns>
        [AllowEveryone]
        [HttpGet("SSOLogin")]
        public IActionResult SSOLogin([Required] string returnUrl)
        {
            return Redirect(samlRequestWrapper.GetRedirectUrl(authenticationConfiguration.SSOLoginUrl, returnUrl));
        }

        /// <summary>
        /// Callback URL for SSO login.
        /// </summary>
        /// <returns>A redirect to relay state.</returns>
        [AllowEveryone]
        [HttpPost("SSOCallback")]
        public IActionResult SSOCallback()
        {
            var cert = fileUtils.ReadFile("Saml/cert.cer");
            var samlResponse = backendHelper.GetParameter("SAMLResponse");
            var relayState = backendHelper.GetParameter("RelayState");
            if (string.IsNullOrEmpty(relayState))
            {
                relayState = radarConfiguration.RadarClientUrl;
            }
            else
            {
                //base64 decode the relay state
                relayState = Encoding.ASCII.GetString(Convert.FromBase64String(relayState));
            }

            samlResponseWrapper.InitResponse(cert, samlResponse);
            if (!samlResponseWrapper.IsValid())
            {
                throw new BadRequestException("Invalid saml token.");
            }

            var username = samlResponseWrapper.GetUsername();
            var email = samlResponseWrapper.GetNameID();
            var wwid = samlResponseWrapper.GetWWID();
            var costCenter = samlResponseWrapper.GetCostCenter();
            var businessGroup = samlResponseWrapper.GetBusinessGroup();
            var businessUnit = samlResponseWrapper.GetBusinessUnit();
            var user = membershipService.EnsureUser(username, email, wwid, costCenter, businessGroup, businessUnit);
            var token = tokenService.GetToken(user.Id, user.Username, user.IsServiceAccount);
            backendHelper.SetCookie("AuthToken", token.Token, token.Expiry);
            backendHelper.SetCookie("ExpiryDate", token.Expiry.ToString(), token.Expiry);
            return Redirect(relayState);
        }

        /// <summary>
        /// Returns all the data required by the client
        /// to display the permissions management pages.
        /// </summary>
        /// <param name="productId">Optional product id.</param>
        /// <returns>All membership data for the client.</returns>
        [Authorize]
        [HttpGet("All")]
        public AllPermissionsDto All(int productId = 0) =>
            new AllPermissionsDto
            {
                Permissions = Permissions(),
                Groups = Groups(),
                Users = Users(),
                Product = productId > 0 ? UsersInProduct(productId) : null,
            };
    }
}
