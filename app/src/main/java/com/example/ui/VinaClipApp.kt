package com.example.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AddCircleOutline
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Subscriptions
import androidx.compose.material.icons.outlined.VideoLibrary
import androidx.compose.material.icons.rounded.AddCircle
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Subscriptions
import androidx.compose.material.icons.rounded.VideoLibrary
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.R
import com.example.auth.signOut
import com.example.data.UiState
import com.example.data.VinaClipRepository
import com.example.ui.screens.ChannelDetailScreen
import com.example.ui.screens.FollowingScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.StudioScreen
import com.example.ui.screens.UploadScreen
import com.example.ui.screens.VideoDetailScreen
import com.example.ui.viewmodel.VinaClipViewModel
import com.google.firebase.firestore.FirebaseFirestore

object VinaClipRoutes {
    const val HOME = "home"
    const val FOLLOWING = "following"
    const val UPLOAD = "upload"
    const val STUDIO = "studio"
    const val VIDEO_DETAIL = "video_detail/{videoId}"
    const val CHANNEL_DETAIL = "channel_detail/{channelId}"

    fun videoDetail(videoId: String): String = "video_detail/$videoId"
    fun channelDetail(channelId: String): String = "channel_detail/$channelId"
}

private data class NavDestinationItem(
    val route: String,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String,
)

@Composable
fun VinaClipAuthenticatedApp(
    currentUserId: String,
    displayName: String,
    photoUrl: String?,
) {
    val vm: VinaClipViewModel = viewModel(
        key = currentUserId,
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) {
                    "APPLICATION_KEY missing from CreationExtras"
                }
                val databaseId = app.getString(R.string.firestore_database_id)
                val db = FirebaseFirestore.getInstance(databaseId)
                VinaClipViewModel(
                    repository = VinaClipRepository(db),
                    currentUserId = currentUserId,
                    currentUserDisplayName = displayName,
                    currentUserPhotoUrl = photoUrl,
                )
            }
        },
    )

    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route
    val snackbarHostState = remember { SnackbarHostState() }
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    LaunchedEffect(vm) {
        vm.messages.collect { msg ->
            snackbarHostState.showSnackbar(msg)
        }
    }

    val myChannelState by vm.myChannelState.collectAsStateWithLifecycle()
    val discoverableChannelsState by vm.discoverableChannelsState.collectAsStateWithLifecycle()
    val filteredPublicVideos by vm.filteredPublicVideos.collectAsStateWithLifecycle()
    val publicVideosState by vm.publicVideosState.collectAsStateWithLifecycle()
    val myVideosState by vm.myVideosState.collectAsStateWithLifecycle()
    val followingState by vm.followingState.collectAsStateWithLifecycle()
    val savedVideosState by vm.savedVideosState.collectAsStateWithLifecycle()
    val selectedCategory by vm.selectedCategory.collectAsStateWithLifecycle()
    val searchQuery by vm.searchQuery.collectAsStateWithLifecycle()
    val isBusy by vm.isBusy.collectAsStateWithLifecycle()
    val activeVideoState by vm.activeVideoState.collectAsStateWithLifecycle()
    val activeCommentsState by vm.activeCommentsState.collectAsStateWithLifecycle()
    val activeVideoLiked by vm.activeVideoLiked.collectAsStateWithLifecycle()
    val activeChannelState by vm.activeChannelState.collectAsStateWithLifecycle()

    val followingIds = (followingState as? UiState.Success)?.data?.map { it.channelId }?.toSet().orEmpty()
    val savedVideoIds = (savedVideosState as? UiState.Success)?.data?.map { it.videoId }?.toSet().orEmpty()
    val discoverableChannels = (discoverableChannelsState as? UiState.Success)?.data.orEmpty()
    val myChannel = (myChannelState as? UiState.Success)?.data

    val navItems = remember {
        listOf(
            NavDestinationItem(VinaClipRoutes.HOME, "Trang chủ", Icons.Rounded.Home, Icons.Outlined.Home, "nav_home"),
            NavDestinationItem(VinaClipRoutes.FOLLOWING, "Theo dõi", Icons.Rounded.Subscriptions, Icons.Outlined.Subscriptions, "nav_following"),
            NavDestinationItem(VinaClipRoutes.UPLOAD, "Đăng video", Icons.Rounded.AddCircle, Icons.Outlined.AddCircleOutline, "nav_upload"),
            NavDestinationItem(VinaClipRoutes.STUDIO, "Kênh", Icons.Rounded.VideoLibrary, Icons.Outlined.VideoLibrary, "nav_studio"),
        )
    }

    val isTopLevelRoute = navItems.any { it.route == currentRoute }

    val navigateToTab: (String) -> Unit = { route ->
        navController.navigate(route) {
            popUpTo(VinaClipRoutes.HOME) { saveState = true }
            launchSingleTop = true
            restoreState = true
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 600.dp

        Scaffold(
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = { SnackbarHost(snackbarHostState) },
            bottomBar = {
                if (!useRail && isTopLevelRoute) {
                    NavigationBar(containerColor = MaterialTheme.colorScheme.surface) {
                        navItems.forEach { item ->
                            val selected = currentRoute == item.route
                            NavigationBarItem(
                                selected = selected,
                                onClick = { navigateToTab(item.route) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) item.selectedIcon else item.unselectedIcon,
                                        contentDescription = item.label,
                                    )
                                },
                                label = { Text(item.label) },
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = MaterialTheme.colorScheme.primary,
                                    selectedTextColor = MaterialTheme.colorScheme.primary,
                                    indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                                ),
                                modifier = Modifier.testTag(item.testTag),
                            )
                        }
                    }
                }
            },
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
            ) {
                if (useRail && isTopLevelRoute) {
                    NavigationRail(
                        containerColor = MaterialTheme.colorScheme.surface,
                        modifier = Modifier.windowInsetsPadding(WindowInsets.safeDrawing),
                    ) {
                        navItems.forEach { item ->
                            val selected = currentRoute == item.route
                            NavigationRailItem(
                                selected = selected,
                                onClick = { navigateToTab(item.route) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) item.selectedIcon else item.unselectedIcon,
                                        contentDescription = item.label,
                                    )
                                },
                                label = { Text(item.label) },
                                modifier = Modifier.testTag("${item.testTag}_rail"),
                            )
                        }
                    }
                }

                Box(
                    modifier = Modifier.weight(1f),
                    contentAlignment = Alignment.TopCenter,
                ) {
                    NavHost(
                        navController = navController,
                        startDestination = VinaClipRoutes.HOME,
                    ) {
                        composable(VinaClipRoutes.HOME) {
                            HomeScreen(
                                videosState = filteredPublicVideos,
                                myChannel = myChannel,
                                selectedCategory = selectedCategory,
                                searchQuery = searchQuery,
                                isBusy = isBusy,
                                onSelectCategory = vm::selectCategory,
                                onSearchQueryChange = vm::updateSearchQuery,
                                onVideoClick = { id ->
                                    vm.openVideo(id)
                                    navController.navigate(VinaClipRoutes.videoDetail(id))
                                },
                                onChannelClick = { chId ->
                                    if (chId == currentUserId) {
                                        navigateToTab(VinaClipRoutes.STUDIO)
                                    } else {
                                        vm.openChannel(chId)
                                        navController.navigate(VinaClipRoutes.channelDetail(chId))
                                    }
                                },
                                onUploadClick = { navigateToTab(VinaClipRoutes.UPLOAD) },
                                onStudioClick = { navigateToTab(VinaClipRoutes.STUDIO) },
                                onSeedShowcase = vm::seedStarterShowcase,
                                onShareRecorded = vm::recordShare,
                            )
                        }

                        composable(VinaClipRoutes.FOLLOWING) {
                            FollowingScreen(
                                currentUserId = currentUserId,
                                followingState = followingState,
                                channelsState = discoverableChannelsState,
                                videosState = publicVideosState,
                                onToggleFollow = vm::toggleFollow,
                                onChannelClick = { chId ->
                                    vm.openChannel(chId)
                                    navController.navigate(VinaClipRoutes.channelDetail(chId))
                                },
                                onVideoClick = { id ->
                                    vm.openVideo(id)
                                    navController.navigate(VinaClipRoutes.videoDetail(id))
                                },
                                onShareRecorded = vm::recordShare,
                            )
                        }

                        composable(VinaClipRoutes.UPLOAD) {
                            UploadScreen(
                                isBusy = isBusy,
                                onPublish = { title, desc, cat, tags, vis, duration, videoUri, preset, thumbUri ->
                                    vm.uploadVideo(
                                        title = title,
                                        description = desc,
                                        category = cat,
                                        tagsRaw = tags,
                                        visibility = vis,
                                        durationSeconds = duration,
                                        videoUri = videoUri,
                                        thumbnailPreset = preset,
                                        thumbnailUri = thumbUri,
                                        onUploaded = { newId ->
                                            vm.openVideo(newId)
                                            navController.navigate(VinaClipRoutes.videoDetail(newId)) {
                                                popUpTo(VinaClipRoutes.HOME)
                                            }
                                        },
                                    )
                                },
                            )
                        }

                        composable(VinaClipRoutes.STUDIO) {
                            StudioScreen(
                                myChannelState = myChannelState,
                                myVideosState = myVideosState,
                                savedVideosState = savedVideosState,
                                fallbackDisplayName = displayName,
                                fallbackPhotoUrl = photoUrl,
                                onUploadClick = { navigateToTab(VinaClipRoutes.UPLOAD) },
                                onVideoClick = { id ->
                                    vm.openVideo(id)
                                    navController.navigate(VinaClipRoutes.videoDetail(id))
                                },
                                onUpdateChannel = vm::updateChannelProfile,
                                onUpdateVideo = vm::updateVideo,
                                onDeleteVideo = vm::deleteVideo,
                                onShareRecorded = vm::recordShare,
                                onSignOut = {
                                    signOut(credentialManager = credentialManager, scope = scope)
                                },
                            )
                        }

                        composable(
                            route = VinaClipRoutes.VIDEO_DETAIL,
                            arguments = listOf(navArgument("videoId") { type = NavType.StringType }),
                        ) { entry ->
                            val videoId = entry.arguments?.getString("videoId").orEmpty()
                            LaunchedEffect(videoId) {
                                if (videoId.isNotBlank()) vm.openVideo(videoId)
                            }
                            VideoDetailScreen(
                                currentUserId = currentUserId,
                                videoState = activeVideoState,
                                commentsState = activeCommentsState,
                                isLiked = activeVideoLiked,
                                isSaved = videoId in savedVideoIds,
                                followingIds = followingIds,
                                channels = discoverableChannels,
                                onBack = { navController.popBackStack() },
                                onChannelClick = { chId ->
                                    if (chId == currentUserId) {
                                        navigateToTab(VinaClipRoutes.STUDIO)
                                    } else {
                                        vm.openChannel(chId)
                                        navController.navigate(VinaClipRoutes.channelDetail(chId))
                                    }
                                },
                                onToggleLike = vm::toggleLike,
                                onToggleSave = vm::toggleSaveVideo,
                                onToggleFollow = vm::toggleFollow,
                                onShareRecorded = vm::recordShare,
                                onPostComment = vm::postComment,
                                onTogglePinComment = vm::togglePinComment,
                                onEditComment = vm::editComment,
                                onDeleteComment = vm::deleteComment,
                            )
                        }

                        composable(
                            route = VinaClipRoutes.CHANNEL_DETAIL,
                            arguments = listOf(navArgument("channelId") { type = NavType.StringType }),
                        ) { entry ->
                            val channelId = entry.arguments?.getString("channelId").orEmpty()
                            LaunchedEffect(channelId) {
                                if (channelId.isNotBlank()) vm.openChannel(channelId)
                            }
                            ChannelDetailScreen(
                                currentUserId = currentUserId,
                                channelState = activeChannelState,
                                publicVideosState = publicVideosState,
                                followingIds = followingIds,
                                onBack = { navController.popBackStack() },
                                onToggleFollow = vm::toggleFollow,
                                onVideoClick = { id ->
                                    vm.openVideo(id)
                                    navController.navigate(VinaClipRoutes.videoDetail(id))
                                },
                                onShareRecorded = vm::recordShare,
                            )
                        }
                    }
                }
            }
        }
    }
}
