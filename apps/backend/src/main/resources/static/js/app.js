document.addEventListener("DOMContentLoaded", function () {
    const timer = document.querySelector("[data-session-start]");

    if (timer) {
        const startedAt = new Date(timer.getAttribute("data-session-start"));
        if (!Number.isNaN(startedAt.getTime())) {
            const tick = function () {
                const now = new Date();
                const elapsedSeconds = Math.max(0, Math.floor((now - startedAt) / 1000));
                const hours = String(Math.floor(elapsedSeconds / 3600)).padStart(2, "0");
                const minutes = String(Math.floor((elapsedSeconds % 3600) / 60)).padStart(2, "0");
                const seconds = String(elapsedSeconds % 60).padStart(2, "0");
                timer.textContent = hours + ":" + minutes + ":" + seconds;
            };

            tick();
            window.setInterval(tick, 1000);
        }
    }

    const moduleSearch = document.querySelector("[data-module-search]");
    if (moduleSearch) {
        const moduleCards = Array.from(document.querySelectorAll("[data-module-card]"));
        const emptyState = document.querySelector("[data-module-search-empty]");

        const filterModules = function () {
            const query = moduleSearch.value.trim().toLowerCase();
            let visibleCount = 0;

            moduleCards.forEach((card) => {
                const haystack = (card.getAttribute("data-filter-text") || card.textContent || "").toLowerCase();
                const isVisible = !query || haystack.includes(query);
                card.hidden = !isVisible;
                if (isVisible) {
                    visibleCount += 1;
                }
            });

            if (emptyState) {
                emptyState.hidden = visibleCount !== 0 || !query;
            }
        };

        moduleSearch.addEventListener("input", filterModules);
        filterModules();
    }

    const noteSearch = document.querySelector("[data-note-search]");
    if (noteSearch) {
        const noteItems = Array.from(document.querySelectorAll("[data-note-item]"));
        const emptyState = document.querySelector("[data-note-search-empty]");

        const filterNotes = function () {
            const query = noteSearch.value.trim().toLowerCase();
            let visibleCount = 0;

            noteItems.forEach((item) => {
                const haystack = (item.getAttribute("data-note-filter") || item.textContent || "").toLowerCase();
                const visible = !query || haystack.includes(query);
                item.hidden = !visible;
                if (visible) {
                    visibleCount += 1;
                }
            });

            if (emptyState) {
                emptyState.hidden = visibleCount !== 0 || !query;
            }
        };

        noteSearch.addEventListener("input", filterNotes);
        filterNotes();
    }

    const applyInsertion = function (textarea, prefix, suffix, fallback) {
        const start = textarea.selectionStart;
        const end = textarea.selectionEnd;
        const selected = textarea.value.slice(start, end);
        const replacement = prefix + (selected || fallback) + suffix;
        textarea.setRangeText(replacement, start, end, "end");
        textarea.focus();
    };

    const noteTemplates = {
        "lecture-summary": "# Topic overview\n\n## Key ideas\n- \n\n## Worked examples\n- \n\n## Revision cues\n- \n",
        "revision-sheet": "# Revision sheet\n\n## Definitions\n- \n\n## Formulas or facts\n- \n\n## Common mistakes\n- \n",
        "question-bank": "# Practice questions\n\n1. \n2. \n3. \n\n## Questions to revisit\n- \n",
        "flashcards": "# Flashcards\n\n- Q: \n  A: \n\n- Q: \n  A: \n"
    };

    const updateNoteStats = function (shell, textarea) {
        if (!shell || !textarea) {
            return;
        }

        const text = textarea.value || "";
        const trimmed = text.trim();
        const words = trimmed ? trimmed.split(/\s+/).length : 0;
        const characters = text.length;
        const readingMinutes = words === 0 ? 0 : Math.max(1, Math.ceil(words / 180));

        const wordCount = shell.querySelector("[data-note-word-count]");
        const characterCount = shell.querySelector("[data-note-character-count]");
        const readingTime = shell.querySelector("[data-note-reading-time]");

        if (wordCount) {
            wordCount.textContent = String(words);
        }
        if (characterCount) {
            characterCount.textContent = String(characters);
        }
        if (readingTime) {
            readingTime.textContent = readingMinutes + " min";
        }
    };

    const autosizeNoteTextarea = function (textarea) {
        if (!textarea) {
            return;
        }
        textarea.style.height = "auto";
        textarea.style.height = Math.max(textarea.scrollHeight, 420) + "px";
    };

    document.querySelectorAll("[data-note-tool]").forEach((button) => {
        button.addEventListener("click", function () {
            const shell = this.closest("[data-note-editor-shell]");
            const textarea = shell ? shell.querySelector("[data-note-editor]") : null;
            if (!textarea) {
                return;
            }

            switch (this.getAttribute("data-note-tool")) {
                case "heading":
                    applyInsertion(textarea, "# ", "", "Heading");
                    break;
                case "subheading":
                    applyInsertion(textarea, "## ", "", "Subheading");
                    break;
                case "bold":
                    applyInsertion(textarea, "**", "**", "Important point");
                    break;
                case "bullets":
                    applyInsertion(textarea, "- ", "", "List item");
                    break;
                case "numbers":
                    applyInsertion(textarea, "1. ", "", "Ordered item");
                    break;
                case "quote":
                    applyInsertion(textarea, "> ", "", "Quoted idea");
                    break;
                case "code":
                    applyInsertion(textarea, "```\n", "\n```", "code sample");
                    break;
                case "link":
                    applyInsertion(textarea, "[", "](https://example.com)", "Reference");
                    break;
                case "divider":
                    applyInsertion(textarea, "\n---\n", "", "");
                    break;
                default:
                    break;
            }

            autosizeNoteTextarea(textarea);
            updateNoteStats(shell, textarea);
        });
    });

    document.querySelectorAll("[data-note-template]").forEach((button) => {
        button.addEventListener("click", function () {
            const shell = this.closest("[data-note-editor-shell]");
            const textarea = shell ? shell.querySelector("[data-note-editor]") : null;
            const template = noteTemplates[this.getAttribute("data-note-template")];
            if (!textarea || !template) {
                return;
            }

            if (textarea.value.trim()) {
                const shouldAppend = window.confirm("Insert this template into the current note? Choose Cancel if you want to keep writing without inserting it.");
                if (!shouldAppend) {
                    return;
                }
                textarea.value = textarea.value.replace(/\s*$/, "") + "\n\n" + template;
            } else {
                textarea.value = template;
            }

            textarea.focus();
            autosizeNoteTextarea(textarea);
            updateNoteStats(shell, textarea);
        });
    });

    document.querySelectorAll("[data-note-editor-shell]").forEach((shell) => {
        const textarea = shell.querySelector("[data-note-editor]");
        if (!textarea) {
            return;
        }

        const syncEditorState = function () {
            autosizeNoteTextarea(textarea);
            updateNoteStats(shell, textarea);
        };

        textarea.addEventListener("input", syncEditorState);
        syncEditorState();
    });

    const previewModal = document.querySelector("[data-file-preview-modal]");
    if (previewModal) {
        const title = previewModal.querySelector("[data-file-preview-title]");
        const image = previewModal.querySelector("[data-file-preview-image]");
        const frame = previewModal.querySelector("[data-file-preview-frame]");
        const video = previewModal.querySelector("[data-file-preview-video]");
        const videoSource = video ? video.querySelector("source") : null;
        const audio = previewModal.querySelector("[data-file-preview-audio]");
        const audioSource = audio ? audio.querySelector("source") : null;
        const fallback = previewModal.querySelector("[data-file-preview-fallback]");
        const openLink = previewModal.querySelector("[data-file-preview-open]");
        const downloadLink = previewModal.querySelector("[data-file-preview-download]");

        const hideAllPreviewStates = function () {
            [image, frame, video, audio, fallback].forEach((element) => {
                if (element) {
                    element.hidden = true;
                }
            });
            if (image) {
                image.src = "";
            }
            if (frame) {
                frame.src = "about:blank";
            }
            if (video && videoSource) {
                video.pause();
                videoSource.src = "";
                video.load();
            }
            if (audio && audioSource) {
                audio.pause();
                audioSource.src = "";
                audio.load();
            }
        };

        const closePreviewModal = function () {
            hideAllPreviewStates();
            previewModal.hidden = true;
            document.body.classList.remove("nv-modal-open");
        };

        document.querySelectorAll("[data-file-preview-trigger]").forEach((trigger) => {
            trigger.addEventListener("click", function () {
                const previewKind = this.getAttribute("data-preview-kind");
                const previewUrl = this.getAttribute("data-preview-url");
                const previewTitle = this.getAttribute("data-preview-title") || "Preview";
                const previewPageUrl = this.getAttribute("data-preview-page-url") || previewUrl;
                const downloadUrl = this.getAttribute("data-preview-download-url") || previewUrl;
                const previewMime = this.getAttribute("data-preview-mime") || "resource";

                hideAllPreviewStates();

                title.textContent = previewTitle;
                openLink.href = previewPageUrl;
                downloadLink.href = downloadUrl;

                if (previewKind === "image" && image) {
                    image.hidden = false;
                    image.src = previewUrl;
                    image.alt = previewTitle;
                } else if (previewKind === "frame" && frame) {
                    frame.hidden = false;
                    frame.src = previewUrl;
                    frame.title = previewTitle;
                } else if (previewKind === "video" && video && videoSource) {
                    video.hidden = false;
                    videoSource.src = previewUrl;
                    videoSource.type = previewMime;
                    video.load();
                } else if (previewKind === "audio" && audio && audioSource) {
                    audio.hidden = false;
                    audioSource.src = previewUrl;
                    audioSource.type = previewMime;
                    audio.load();
                } else if (fallback) {
                    fallback.hidden = false;
                }

                previewModal.hidden = false;
                document.body.classList.add("nv-modal-open");
            });
        });

        previewModal.querySelectorAll("[data-file-preview-close]").forEach((closer) => {
            closer.addEventListener("click", closePreviewModal);
        });

        document.addEventListener("keydown", function (event) {
            if (event.key === "Escape" && !previewModal.hidden) {
                closePreviewModal();
            }
        });
    }

    const codeGroup = document.querySelector("[data-code-group]");
    if (codeGroup) {
        const hidden = codeGroup.querySelector('input[type="hidden"][name="code"]');
        const boxes = Array.from(codeGroup.querySelectorAll("[data-code-input]"));

        const syncHidden = function () {
            hidden.value = boxes.map((input) => input.value).join("");
        };

        boxes.forEach((input, index) => {
            input.addEventListener("input", function () {
                this.value = this.value.replace(/\D/g, "").slice(0, 1);
                syncHidden();
                if (this.value && index < boxes.length - 1) {
                    boxes[index + 1].focus();
                }
            });

            input.addEventListener("keydown", function (event) {
                if (event.key === "Backspace" && !this.value && index > 0) {
                    boxes[index - 1].focus();
                }
            });

            input.addEventListener("paste", function (event) {
                event.preventDefault();
                const pasted = (event.clipboardData || window.clipboardData).getData("text").replace(/\D/g, "").slice(0, boxes.length);
                boxes.forEach((box, boxIndex) => {
                    box.value = pasted[boxIndex] || "";
                });
                syncHidden();
                const nextIndex = Math.min(pasted.length, boxes.length - 1);
                boxes[nextIndex].focus();
            });
        });
    }
    const selectedNoteShell = document.getElementById("selected-note-shell");
    if (selectedNoteShell) {
        selectedNoteShell.scrollIntoView({ behavior: 'smooth', block: 'start' });

        const editModeToggles = selectedNoteShell.querySelectorAll("[data-note-edit-toggle]");
        const previewModeToggles = selectedNoteShell.querySelectorAll("[data-note-preview-toggle]");
        const previewContainer = selectedNoteShell.querySelector("[data-note-preview-container]");
        const editorContainer = selectedNoteShell.querySelector("[data-note-editor-container]");
        const modeDesc = selectedNoteShell.querySelector("[data-note-mode-desc]");

        const setEditMode = function (isEdit) {
            if (previewContainer) previewContainer.hidden = isEdit;
            if (editorContainer) editorContainer.hidden = !isEdit;
            editModeToggles.forEach(toggle => toggle.hidden = isEdit);
            previewModeToggles.forEach(toggle => toggle.hidden = !isEdit);
            
            if (modeDesc) {
                modeDesc.textContent = isEdit 
                    ? 'Edit mode keeps the note lightweight and structured. Save returns you to preview mode.' 
                    : 'Preview mode keeps the workspace calmer and easier to scan between notes.';
            }
        };

        const startEdit = selectedNoteShell.getAttribute("data-start-edit") === "true";
        setEditMode(startEdit);

        editModeToggles.forEach(toggle => {
            toggle.addEventListener("click", () => setEditMode(true));
        });

        previewModeToggles.forEach(toggle => {
            toggle.addEventListener("click", () => setEditMode(false));
        });
    }
});
