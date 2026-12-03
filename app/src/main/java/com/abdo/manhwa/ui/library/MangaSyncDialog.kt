                            if (r.missing.isNotEmpty()) {
                                Spacer(Modifier.height(10.dp))
                                Text("الفصول المتبقية (اضغط للتحميل الفردي):", style = MaterialTheme.typography.labelMedium)
                                LazyColumn(modifier = Modifier.heightIn(max = 220.dp)) {
                                    items(r.missing, key = { it.url }) { ch ->
                                        val t = mine.firstOrNull { it.key == ch.url.substringBefore('#') }
                                        // Track selection for multi-download
                                        val isSelected = selectedChapters.contains(ch.url)
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text(
                                                ch.title,
                                                modifier = Modifier.weight(1f),
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            // Selection checkbox
                                            Checkbox(
                                                checked = isSelected,
                                                onCheckedChange = { checked ->
                                                    if (checked) {
                                                        selectedChapters.add(ch.url)
                                                    } else {
                                                        selectedChapters.remove(ch.url)
                                                    }
                                                }
                                            )
                                            when {
                                                t == null -> IconButton(onClick = {
                                                    ensureNotificationPermission()
                                                    if (!isSelected) {
                                                        DownloadCenter.downloadChapters(manga.title, r, listOf(ch))
                                                    }
                                                }) { Icon(Icons.Filled.Download, contentDescription = "تحميل") }

                                                t.status == DlStatus.DONE ->
                                                    Icon(Icons.Filled.CheckCircle, contentDescription = "تم", tint = MaterialTheme.colorScheme.primary)

                                                t.status == DlStatus.FAILED -> IconButton(onClick = {
                                                    DownloadCenter.resume(t.key)
                                                }) { Icon(Icons.Filled.Refresh, contentDescription = "إعادة", tint = MaterialTheme.colorScheme.error) }

                                                t.status == DlStatus.PAUSED ->
                                                    Text("متوقف", style = MaterialTheme.typography.labelSmall)

                                                else -> Text(
                                                    if (t.status == DlStatus.DOWNLOADING) "${(t.percent * 100).toInt()}%" else "…",
                                                    style = MaterialTheme.typography.labelSmall
                                                )
                                            }
                                        }
                                    }
                                }
                            }
