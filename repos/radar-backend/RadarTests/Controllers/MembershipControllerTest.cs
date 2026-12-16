using System;
using Microsoft.AspNetCore.Mvc;
using NSubstitute;
using RadarBackend.Configuration;
using RadarBackend.Controllers;
using RadarBackend.Exceptions.impl;
using RadarBackend.Exceptions.impl;
using RadarBackend.Libraries;
using RadarBackend.Mocks;
using RadarBackend.Models.Entities;
using RadarBackend.Models.Local.Membership;
using RadarBackend.Models.Local.Security;
using RadarBackend.Models.Output;
using RadarBackend.Models.Output.Membership;
using RadarBackend.Security;
using RadarBackend.Services;

namespace RadarTests.Controllers
{
    public class MembershipControllerTest
    {
        private class TestBundle
        {
            public required IAuthenticationConfiguration AuthenticationConfiguration { get; set; }
            public required IAuthService AuthService { get; set; }
            public required IBackendHelper BackendHelper { get; set; }
            public required IClaimHandler ClaimHandler { get; set; }
            public required IRadarConfiguration RadarConfiguration { get; set; }
            public required IFileUtils FileUtils { get; set; }
            public required IJenkinsService JenkinsService { get; set; }
            public required IMembershipService MembershipService { get; set; }
            public required IProductService ProductService { get; set; }
            public required ISamlRequestWrapper SamlRequestWrapper { get; set; }
            public required ITokenService TokenService { get; set; }
            public required ISamlResponseWrapper SamlResponseWrapper { get; set; }
            public required TimeProvider TimeProvider { get; set; }
            public required MembershipController Controller { get; set; }
        }

        private static TestBundle GetBundle()
        {
            var authenticationConfiguration = Dependencies.GetInstance<IAuthenticationConfiguration>();
            var authService = Dependencies.GetInstance<IAuthService>();
            var backendHelper = Dependencies.GetInstance<IBackendHelper>();
            var claimHandler = Dependencies.GetInstance<IClaimHandler>();
            var radarConfiguration = Dependencies.GetInstance<IRadarConfiguration>();
            var fileUtils = Dependencies.GetInstance<IFileUtils>();
            var jenkinsService = Dependencies.GetInstance<IJenkinsService>();
            var membershipService = Dependencies.GetInstance<IMembershipService>();
            var productService = Dependencies.GetInstance<IProductService>();
            var samlRequestWrapper = Dependencies.GetInstance<ISamlRequestWrapper>();
            var samlResponseWrapper = Dependencies.GetInstance<ISamlResponseWrapper>();
            var tokenService = Dependencies.GetInstance<ITokenService>();
            var timeProvider = Dependencies.GetInstance<TimeProvider>();
            return new TestBundle
            {
                AuthenticationConfiguration = authenticationConfiguration,
                AuthService = authService,
                BackendHelper = backendHelper,
                ClaimHandler = claimHandler,
                RadarConfiguration = radarConfiguration,
                FileUtils = fileUtils,
                JenkinsService = jenkinsService,
                MembershipService = membershipService,
                ProductService = productService,
                SamlRequestWrapper = samlRequestWrapper,
                SamlResponseWrapper = samlResponseWrapper,
                TokenService = tokenService,
                TimeProvider = timeProvider,
                Controller = new MembershipController(
                    authenticationConfiguration,
                    authService,
                    backendHelper,
                    claimHandler,
                    radarConfiguration,
                    fileUtils,
                    jenkinsService,
                    membershipService,
                    productService,
                    samlRequestWrapper,
                    samlResponseWrapper,
                    tokenService,
                    timeProvider
                ),
            };
        }

        #region Unit Tests for Authenticate POST

        [Test]
        public void AuthenticateTest()
        {
            var bundle = GetBundle();
            var actual = bundle.Controller.Authenticate(
                new LogInModel { username = "test user name 1401", password = "test user password 1401" }
            );
            JsonAssert.AreEqual(AuthMocks.GetToken(), actual);
        }

        [Test]
        public void AuthenticateUnauthorizedTest()
        {
            var bundle = GetBundle();
            var ex = Assert.Throws<UnauthorizedException>(() =>
                bundle.Controller.Authenticate(new LogInModel { username = "", password = "invalid" })
            );
            Assert.AreEqual("Incorrect username or password.", ex.Message);
        }

        #endregion

        #region Unit Tests for AuthenticateService POST

        [Test]
        public void AuthenticateServiceNonExistingUserTest()
        {
            var bundle = GetBundle();
            var ex = Assert.Throws<UnauthorizedException>(() =>
                bundle.Controller.AuthenticateService(new LogInModel { username = "invalid", password = "test user password 1401" })
            );
            Assert.AreEqual("Incorrect username or password for user 'invalid'.", ex.Message);
        }

        [Test]
        public void AuthenticateServicePasswordMissmatchTest()
        {
            var bundle = GetBundle();
            var ex = Assert.Throws<UnauthorizedException>(() =>
                bundle.Controller.AuthenticateService(
                    new LogInModel { username = "test user name 1401", password = "test user password 1401" }
                )
            );
            Assert.AreEqual("Incorrect username or password for user 'test user name 1401'.", ex.Message);
        }

        [Test]
        public void AuthenticateServiceSuccessTest()
        {
            var bundle = GetBundle();
            var actual = bundle.Controller.AuthenticateService(
                new LogInModel { username = "test user name 1402", password = "test user password 1402" }
            );
            JsonAssert.AreEqual(AuthMocks.GetToken(), actual);
        }

        #endregion

        #region Unit Tests for LogOut POST

        [Test]
        public void LogOutTest()
        {
            var bundle = GetBundle();
            Assert.DoesNotThrow(() => bundle.Controller.LogOut());
        }

        #endregion

        #region Unit Tests for Groups [GET]

        [Test]
        public void GetGroupsSuccess()
        {
            var bundle = GetBundle();
            var actual = bundle.Controller.Groups();
            JsonAssert.AreEqual(UserMocks.GetGroupCountsDto(), actual);
        }

        #endregion

        #region Unit Tests for Group [GET]

        [Test]
        public void GetGroupSuccess()
        {
            var bundle = GetBundle();
            var actual = bundle.Controller.Group(2001);
            JsonAssert.AreEqual(UserMocks.GetUserGroupDto(), actual);
        }

        [Test]
        public void GetGroupByNameSuccess()
        {
            var bundle = GetBundle();
            var actual = bundle.Controller.Group(null, "test user group name 2001");
            JsonAssert.AreEqual(UserMocks.GetUserGroupDto(), actual);
        }

        [Test]
        public void GetGroupNotFound()
        {
            var bundle = GetBundle();
            var ex = Assert.Throws<NotFoundException>(() => bundle.Controller.Group(0));
            JsonAssert.AreEqual("Group not found.", ex.Message);
        }

        #endregion

        #region Unit Tests for EditGroup [POST]

        [Test]
        public void EditGroupSuccess()
        {
            var bundle = GetBundle();
            bundle.Controller.EditGroup(new EditGroupModel { groupId = 2002, name = "test user group name 2002" });
            bundle.MembershipService.Received().EditGroup(2002, "test user group name 2002", 1401);
        }

        [Test]
        public void EditGroupRestricted()
        {
            var bundle = GetBundle();
            var model = new EditGroupModel { groupId = 2001, name = "test user group name 2001" };
            var ex = Assert.Throws<RestrictedGroupException>(() => bundle.Controller.EditGroup(model));
            Assert.AreEqual("The group with id '2001' is restricted and cannot be edited.", ex.Message);
        }

        [Test]
        public void EditGroupNotFound()
        {
            var bundle = GetBundle();
            var model = new EditGroupModel { groupId = 0, name = "test user group name 0" };
            var ex = Assert.Throws<NotFoundException>(() => bundle.Controller.EditGroup(model));
            Assert.AreEqual("The group with id '0' was not found.", ex.Message);
        }

        [Test]
        public void EditGroupAlreadyExists()
        {
            var bundle = GetBundle();
            var model = new EditGroupModel { groupId = 2002, name = "test user group name 2001" };
            var ex = Assert.Throws<AlreadyExistsException>(() => bundle.Controller.EditGroup(model));
            Assert.AreEqual("The group with name 'test user group name 2001' already exists.", ex.Message);
        }

        #endregion

        #region Unit Tests for DeleteGroup [POST]

        [Test]
        public void DeleteGroupSuccess()
        {
            var bundle = GetBundle();
            var model = new DeleteGroupModel { groupId = 2002 };
            bundle.Controller.DeleteGroup(model);
            bundle.MembershipService.Received().RemoveAllPermissionsFromGroup(2002);
            bundle.MembershipService.Received().RemoveAllUsersFromGroup(2002);
            bundle.MembershipService.Received().DeleteGroup(2002);
        }

        [Test]
        public void DeleteGroupNotFound()
        {
            var bundle = GetBundle();
            var model = new DeleteGroupModel { groupId = 0 };
            var ex = Assert.Throws<NotFoundException>(() => bundle.Controller.DeleteGroup(model));
            Assert.AreEqual("The group with id '0' was not found.", ex.Message);
        }

        [Test]
        public void DeleteGroupRestricted()
        {
            var bundle = GetBundle();
            var model = new DeleteGroupModel { groupId = 2001 };
            var ex = Assert.Throws<RestrictedGroupException>(() => bundle.Controller.DeleteGroup(model));
            Assert.AreEqual("The group with id '2001' is restricted and cannot be edited.", ex.Message);
        }

        #endregion

        #region Unit Tests for ProductGroup [GET]

        [Test]
        public void GetProductGroupSuccess()
        {
            var bundle = GetBundle();
            var actual = bundle.Controller.ProductGroup(2101);
            JsonAssert.AreEqual(UserMocks.GetProductGroupDto(), actual);
        }

        #endregion

        #region Unit Tests for EditProductGroup [POST]

        [Test]
        public void EditProductGroupSuccess()
        {
            var bundle = GetBundle();
            var model = new EditGroupModel { groupId = 2102, name = "test product group name 2102" };
            bundle.Controller.EditProductGroup(model);
            bundle.MembershipService.Received().EditProductGroup(2102, "test product group name 2102", 1401);
        }

        [Test]
        public void EditProductGroupRestricted()
        {
            var bundle = GetBundle();
            var model = new EditGroupModel { groupId = 2101, name = "test product group name 2101" };
            var ex = Assert.Throws<RestrictedGroupException>(() => bundle.Controller.EditProductGroup(model));
            Assert.AreEqual("The group with id '2101' is restricted and cannot be edited.", ex.Message);
        }

        [Test]
        public void EditProductGroupNotFound()
        {
            var bundle = GetBundle();
            var model = new EditGroupModel { groupId = 0, name = "test product group name 0" };
            var ex = Assert.Throws<NotFoundException>(() => bundle.Controller.EditProductGroup(model));
            Assert.AreEqual("The group with id '0' was not found.", ex.Message);
        }

        [Test]
        public void EditProductGroupAlreadyExists()
        {
            var bundle = GetBundle();
            var model = new EditGroupModel { groupId = 2102, name = "test user group name 2101" };
            var ex = Assert.Throws<AlreadyExistsException>(() => bundle.Controller.EditProductGroup(model));
            Assert.AreEqual("The group with name 'test user group name 2101' already exists.", ex.Message);
        }

        #endregion

        #region Unit Tests for DeleteProductGroup [POST]

        [Test]
        public void DeleteProductGroupSuccess()
        {
            var bundle = GetBundle();
            var model = new DeleteGroupModel { groupId = 2102 };
            bundle.Controller.DeleteProductGroup(model);
            bundle.MembershipService.Received().RemoveAllPermissionsFromProductGroup(2102);
            bundle.MembershipService.Received().RemoveAllUsersFromProductGroup(2102);
            bundle.MembershipService.Received().DeleteProductGroup(2102);
        }

        [Test]
        public void DeleteProductGroupNotFound()
        {
            var bundle = GetBundle();
            var model = new DeleteGroupModel { groupId = 0 };
            var ex = Assert.Throws<NotFoundException>(() => bundle.Controller.DeleteProductGroup(model));
            Assert.AreEqual("The group with id '0' was not found.", ex.Message);
        }

        [Test]
        public void DeleteProductGroupRestricted()
        {
            var bundle = GetBundle();
            var model = new DeleteGroupModel { groupId = 2101 };
            var ex = Assert.Throws<RestrictedGroupException>(() => bundle.Controller.DeleteProductGroup(model));
            Assert.AreEqual("The group with id '2101' is restricted and cannot be edited.", ex.Message);
        }

        #endregion

        #region Unit Tests for Users [GET]

        [Test]
        public void UsersSuccess()
        {
            var bundle = GetBundle();
            var actual = bundle.Controller.Users();
            JsonAssert.AreEqual(UserMocks.GetUserDtos(), actual);
        }

        #endregion

        #region Unit Tests for AddUsersToGroup [POST]

        [Test]
        public void AddUsersToGroupSuccess()
        {
            var bundle = GetBundle();
            var model = new UserGroupModel { groupId = 2001, userIds = new int[] { 1401 } };
            bundle.Controller.AddUsersToGroup(model);
            bundle.MembershipService.Received().AddUsersToGroup(Arg.Any<int[]>(), 2001, 1401);
        }

        [Test]
        public void AddUsersToGroupNotFound()
        {
            var bundle = GetBundle();
            var model = new UserGroupModel { groupId = 0, userIds = new int[] { 1401 } };
            var ex = Assert.Throws<NotFoundException>(() => bundle.Controller.AddUsersToGroup(model));
            Assert.AreEqual("The group with id '0' was not found.", ex.Message);
        }

        [Test]
        public void AddUsersToGroupUsersNotFound()
        {
            var bundle = GetBundle();
            var model = new UserGroupModel { groupId = 2002, userIds = new int[] { 0 } };
            var ex = Assert.Throws<BadRequestException>(() => bundle.Controller.AddUsersToGroup(model));
            Assert.AreEqual("One or more of the user ids are invalid.", ex.Message);
        }

        #endregion

        #region Unit Tests for RemoveUsersFromGroup [POST]

        [Test]
        public void RemoveUsersFromGroupSuccess()
        {
            var bundle = GetBundle();
            var model = new UserGroupModel { groupId = 2001, userIds = new int[] { 1401 } };
            bundle.Controller.RemoveUsersFromGroup(model);
            bundle.MembershipService.Received().RemoveUsersFromGroup(Arg.Any<int[]>(), 2001);
        }

        [Test]
        public void RemoveUsersFromGroupNotFound()
        {
            var bundle = GetBundle();
            var model = new UserGroupModel { groupId = 0, userIds = new int[] { 1401 } };
            var ex = Assert.Throws<NotFoundException>(() => bundle.Controller.RemoveUsersFromGroup(model));
            Assert.AreEqual("The group with id '0' was not found.", ex.Message);
        }

        [Test]
        public void RemoveUsersFromGroupUsersNotFound()
        {
            var bundle = GetBundle();
            var model = new UserGroupModel { groupId = 2002, userIds = new int[] { 0 } };
            var ex = Assert.Throws<BadRequestException>(() => bundle.Controller.RemoveUsersFromGroup(model));
            Assert.AreEqual("One or more of the user ids are invalid.", ex.Message);
        }

        #endregion

        #region Unit Tests for Permissions [GET]

        [Test]
        public void PermissionsSuccess()
        {
            var bundle = GetBundle();
            var actual = bundle.Controller.Permissions();
            Assert.Less(0, actual.Count());
        }

        #endregion

        #region Unit Tests for AddPermissionsToGroup [POST]

        [Test]
        public void AddPermissionsToGroupSuccess()
        {
            var bundle = GetBundle();
            var model = new PermissionGroupModel { groupId = 2001, permissions = new string[] { "test permission" } };
            bundle.Controller.AddPermissionsToGroup(model);
            bundle.MembershipService.Received().AddPermissionsToGroup(Arg.Any<string[]>(), 2001, 1401);
        }

        [Test]
        public void AddPermissionsToGroupNotFound()
        {
            var bundle = GetBundle();
            var model = new PermissionGroupModel { groupId = 0, permissions = new string[] { "test permission" } };
            var ex = Assert.Throws<NotFoundException>(() => bundle.Controller.AddPermissionsToGroup(model));
            Assert.AreEqual("The group with id '0' was not found.", ex.Message);
        }

        #endregion

        #region Unit Tests for RemovePermissionsFromGroup [POST]

        [Test]
        public void RemovePermissionsFromGroupSuccess()
        {
            var bundle = GetBundle();
            var model = new PermissionGroupModel { groupId = 2001, permissions = new string[] { "test permission" } };
            bundle.Controller.RemovePermissionsFromGroup(model);
            bundle.MembershipService.Received().RemovePermissionsFromGroup(Arg.Any<string[]>(), 2001);
        }

        [Test]
        public void RemovePermissionsFromGroupNotFound()
        {
            var bundle = GetBundle();
            var model = new PermissionGroupModel { groupId = 0, permissions = new string[] { "test permission" } };
            var ex = Assert.Throws<NotFoundException>(() => bundle.Controller.RemovePermissionsFromGroup(model));
            Assert.AreEqual("The group with id '0' was not found.", ex.Message);
        }

        #endregion

        #region Unit Tests for UsersInProduct [GET]

        [Test]
        public void UsersInProductSuccess()
        {
            var bundle = GetBundle();
            var actual = bundle.Controller.UsersInProduct(1501);
            JsonAssert.AreEqual(UserMocks.GetProductUserDtos(), actual);
        }

        #endregion

        #region Unit Tests for AddUsersToProduct [POST]

        [Test]
        public void AddUsersToProductSuccess()
        {
            var bundle = GetBundle();
            var model = new UserProductModel { productId = 1501, userIds = new int[] { 1401 } };
            bundle.Controller.AddUsersToProduct(model);
        }

        [Test]
        public void AddUsersToProductNotFound()
        {
            var bundle = GetBundle();
            var model = new UserProductModel { productId = 0, userIds = new int[] { 1401 } };
            var ex = Assert.Throws<NotFoundException>(() => bundle.Controller.AddUsersToProduct(model));
            Assert.AreEqual("The product with id '0' was not found.", ex.Message);
        }

        [Test]
        public void AddUsersToProductServerNotReady()
        {
            var bundle = GetBundle();
            var model = new UserProductModel { productId = 1503, userIds = new int[] { 1401 } };
            var ex = Assert.Throws<InvalidServerStatusException>(() => bundle.Controller.AddUsersToProduct(model));
            Assert.AreEqual("The operation cannot be completed because the server is at status 'invalid'.", ex.Message);
        }

        [Test]
        public void AddUsersToProductUsersNotFound()
        {
            var bundle = GetBundle();
            var model = new UserProductModel { productId = 1502, userIds = new int[] { 0 } };
            var ex = Assert.Throws<BadRequestException>(() => bundle.Controller.AddUsersToProduct(model));
            Assert.AreEqual("One or more of the user ids are invalid.", ex.Message);
        }

        #endregion

        #region Unit Tests for RemoveUsersFromProduct [POST]

        [Test]
        public void RemoveUsersFromProductSuccess()
        {
            var bundle = GetBundle();
            var model = new UserProductModel { productId = 1501, userIds = new int[] { 1401 } };
            bundle.Controller.RemoveUsersFromProduct(model);
        }

        [Test]
        public void RemoveUsersFromProductNotFound()
        {
            var bundle = GetBundle();
            var model = new UserProductModel { productId = 0, userIds = new int[] { 1401 } };
            var ex = Assert.Throws<NotFoundException>(() => bundle.Controller.RemoveUsersFromProduct(model));
            Assert.AreEqual("The product with id '0' was not found.", ex.Message);
        }

        [Test]
        public void RemoveUsersFromProductNoAdminsLeft()
        {
            var bundle = GetBundle();
            var model = new UserProductModel { productId = 1502, userIds = new int[] { 1401 } };
            var ex = Assert.Throws<BadRequestException>(() => bundle.Controller.RemoveUsersFromProduct(model));
            Assert.AreEqual("Cannot remove the last administrator from the product.", ex.Message);
        }

        [Test]
        public void RemoveUsersFromProductServerNotReady()
        {
            var bundle = GetBundle();
            var model = new UserProductModel { productId = 1503, userIds = new int[] { 1401 } };
            var ex = Assert.Throws<InvalidServerStatusException>(() => bundle.Controller.RemoveUsersFromProduct(model));
            Assert.AreEqual("The operation cannot be completed because the server is at status 'invalid'.", ex.Message);
        }

        [Test]
        public void RemoveUsersFromProductUsersNotFound()
        {
            var bundle = GetBundle();
            var model = new UserProductModel { productId = 1505, userIds = new int[] { 0 } };
            var ex = Assert.Throws<BadRequestException>(() => bundle.Controller.RemoveUsersFromProduct(model));
            Assert.AreEqual("One or more of the user ids are invalid.", ex.Message);
        }

        #endregion

        #region Unit Tests for UpdateProductGroupUser [POST]

        [Test]
        public void UpdateProductGroupUserSuccess()
        {
            var bundle = GetBundle();
            var model = new UpdateProductUserModel
            {
                groupId = 2101,
                productId = 1501,
                userId = 1401,
            };
            bundle.Controller.UpdateProductGroupUser(model);
        }

        [Test]
        public void UpdateProductGroupUserGroupNotFound()
        {
            var bundle = GetBundle();
            var model = new UpdateProductUserModel
            {
                groupId = 0,
                productId = 1501,
                userId = 1401,
            };
            var ex = Assert.Throws<NotFoundException>(() => bundle.Controller.UpdateProductGroupUser(model));
            Assert.AreEqual("The group with id '0' was not found.", ex.Message);
        }

        [Test]
        public void UpdateProductGroupUserProductNotFound()
        {
            var bundle = GetBundle();
            var model = new UpdateProductUserModel
            {
                groupId = 2101,
                productId = 0,
                userId = 1401,
            };
            var ex = Assert.Throws<NotFoundException>(() => bundle.Controller.UpdateProductGroupUser(model));
            Assert.AreEqual("The product with id '0' was not found.", ex.Message);
        }

        [Test]
        public void UpdateProductGroupUserAdminWontExist()
        {
            var bundle = GetBundle();
            var model = new UpdateProductUserModel
            {
                groupId = 2101,
                productId = 1502,
                userId = 1401,
            };
            var ex = Assert.Throws<BadRequestException>(() => bundle.Controller.UpdateProductGroupUser(model));
            Assert.AreEqual("Product must contain at least one administrator.", ex.Message);
        }

        [Test]
        public void UpdateProductGroupUserUserNotInGroup()
        {
            var bundle = GetBundle();
            var model = new UpdateProductUserModel
            {
                groupId = 2101,
                productId = 1503,
                userId = 1401,
            };
            var ex = Assert.Throws<BadRequestException>(() => bundle.Controller.UpdateProductGroupUser(model));
            Assert.AreEqual("The user does not belong to the product.", ex.Message);
        }

        #endregion

        #region Unit Tests for AddPermissionsToProductGroup [POST]

        [Test]
        public void AddPermissionsToProductGroupSuccess()
        {
            var bundle = GetBundle();
            var model = new PermissionGroupModel { groupId = 2101, permissions = new string[] { "test permission" } };
            bundle.Controller.AddPermissionsToProductGroup(model);
            bundle.MembershipService.Received().AddPermissionsToProductGroup(Arg.Any<string[]>(), 2101, 1401);
        }

        [Test]
        public void AddPermissionsToProductGroupNotFound()
        {
            var bundle = GetBundle();
            var model = new PermissionGroupModel { groupId = 0, permissions = new string[] { "test permission" } };
            var ex = Assert.Throws<NotFoundException>(() => bundle.Controller.AddPermissionsToProductGroup(model));
            Assert.AreEqual("The group with id '0' was not found.", ex.Message);
        }

        #endregion

        #region Unit Tests for RemovePermissionsFromProductGroup [POST]

        [Test]
        public void RemovePermissionsFromProductGroupSuccess()
        {
            var bundle = GetBundle();
            var model = new PermissionGroupModel { groupId = 2101, permissions = new string[] { "test permissions" } };
            bundle.Controller.RemovePermissionsFromProductGroup(model);
            bundle.MembershipService.Received().RemovePermissionsFromProductGroup(Arg.Any<string[]>(), 2101);
        }

        [Test]
        public void RemovePermissionsFromProductGroupNotFound()
        {
            var bundle = GetBundle();
            var model = new PermissionGroupModel { groupId = 0, permissions = new string[] { "test permission" } };
            var ex = Assert.Throws<NotFoundException>(() => bundle.Controller.RemovePermissionsFromProductGroup(model));
            Assert.AreEqual("The group with id '0' was not found.", ex.Message);
        }

        #endregion

        #region Unit Tests for Group [POST]

        [Test]
        public void GroupSuccess()
        {
            var bundle = GetBundle();
            var model = new CreateGroupModel { name = "test group" };
            var actual = bundle.Controller.Group(model);
            JsonAssert.AreEqual(new IdDto { Id = 2004 }, actual);
        }

        [Test]
        public void GroupAlreadyExists()
        {
            var bundle = GetBundle();
            var model = new CreateGroupModel { name = "test user group name 2001" };
            var ex = Assert.Throws<AlreadyExistsException>(() => bundle.Controller.Group(model));
            Assert.AreEqual("The group with name 'test user group name 2001' already exists.", ex.Message);
        }

        #endregion

        #region Unit Tests for ProductGroup [POST]

        [Test]
        public void ProductGroupSuccess()
        {
            var bundle = GetBundle();
            var model = new CreateGroupModel { name = "test group" };
            var actual = bundle.Controller.ProductGroup(model);
            JsonAssert.AreEqual(new IdDto { Id = 2104 }, actual);
        }

        [Test]
        public void ProductGroupAlreadyExists()
        {
            var bundle = GetBundle();
            var model = new CreateGroupModel { name = "test user group name 2101" };
            var ex = Assert.Throws<AlreadyExistsException>(() => bundle.Controller.ProductGroup(model));
            Assert.AreEqual("The group with name 'test user group name 2101' already exists.", ex.Message);
        }

        #endregion

        #region Unit Tests for LoggedInUserPermissions [GET]
        [Test]
        public void LoggedInUserPermissionsUserIsRootTest()
        {
            var bundle = GetBundle();
            bundle
                .MembershipService.GetGroupsByUser(Arg.Any<int>())
                .Returns(new List<GroupUser> { new GroupUser { Group = new Group { Name = "ROOT" } } });
            var actual = bundle.Controller.LoggedInUserPermissions();
            JsonAssert.AreEqual(
                new UserPermissionsDto
                {
                    isRoot = true,
                    global = new List<string>(),
                    productGroups = new List<ProductPermissionsDto>(),
                },
                actual
            );
        }

        [Test]
        public void LoggedInUserPermissionsUserIsNotRootTest()
        {
            var bundle = GetBundle();
            bundle
                .MembershipService.GetGroupsByUser(Arg.Any<int>())
                .Returns(
                    new List<GroupUser>()
                    {
                        new GroupUser
                        {
                            Group = new Group
                            {
                                Name = "test user group name",
                                GroupPermissions = new List<GroupPermission> { new GroupPermission { Permission = "test permission one" } },
                            },
                        },
                    }
                );
            bundle
                .MembershipService.GetProductGroupsByUserId(Arg.Any<int>())
                .Returns(
                    new List<ProductGroup>
                    {
                        new ProductGroup
                        {
                            Name = "test product group name",
                            ProductGroupPermissions = new List<ProductGroupPermission>
                            {
                                new ProductGroupPermission { Permission = "test permission two" },
                            },
                            ProductGroupUsers = new List<ProductGroupUser>
                            {
                                new ProductGroupUser { UserId = 1401, ProductId = 1501 },
                                new ProductGroupUser
                                {
                                    UserId = 1402, //Another user
                                    ProductId = 1502,
                                },
                            },
                        },
                    }
                );
            var actual = bundle.Controller.LoggedInUserPermissions();
            JsonAssert.AreEqual(
                new UserPermissionsDto
                {
                    isRoot = false,
                    global = new List<string> { "test permission one" },
                    productGroups = new List<ProductPermissionsDto>
                    {
                        new ProductPermissionsDto
                        {
                            name = "test product group name",
                            permissions = new List<string> { "test permission two" },
                            productIds = new List<int> { 1501 },
                        },
                    },
                },
                actual
            );
        }

        #endregion


        #region Unit Tests for SSOLogin [GET]

        [Test]
        public void SsoLoginSuccess()
        {
            var bundle = GetBundle();
            var actual = bundle.Controller.SSOLogin("http://radar.example.com/");
            Assert.IsInstanceOf<RedirectResult>(actual);
            var redirect = actual as RedirectResult;
            Assert.AreEqual("http://redirect.example.com/", redirect?.Url);
        }

        #endregion

        #region Unit Tests for SSOCallback [POST]

        [Test]
        public void SsoCallbackInvalidResponse()
        {
            var bundle = GetBundle();
            bundle.SamlResponseWrapper.IsValid().Returns(false);
            var ex = Assert.Throws<BadRequestException>(() => bundle.Controller.SSOCallback());
            Assert.AreEqual("Invalid saml token.", ex.Message);
        }

        [Test]
        public void SsoCallbackSuccess()
        {
            var bundle = GetBundle();
            bundle.SamlResponseWrapper.IsValid().Returns(true);
            var actual = bundle.Controller.SSOCallback();
            Assert.IsInstanceOf<RedirectResult>(actual);
            var redirect = actual as RedirectResult;
            Assert.AreEqual("http://redirect.example.com/", redirect?.Url);
        }

        [Test]
        public void SsoCallbackSuccessWithDefaultRelayState()
        {
            var bundle = GetBundle();
            bundle.SamlResponseWrapper.IsValid().Returns(true);
            var actual = bundle.Controller.SSOCallback();
            Assert.IsInstanceOf<RedirectResult>(actual);
            var redirect = actual as RedirectResult;
            Assert.AreEqual("http://redirect.example.com/", redirect?.Url);
        }

        #endregion
    }
}
